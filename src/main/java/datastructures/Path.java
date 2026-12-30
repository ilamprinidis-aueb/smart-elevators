package datastructures;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.LongUnaryOperator;

public class Path {
  public enum StopType {
    PICKUP,
    DROPOFF
  }

  public enum RequestStatus {
    WAITING,
    PICKED,
  }

  public record Stop(int floor, StopType type, long timestamp, int id) {}
  ;

  public record Request(int from, int to, long timestamp, int id, RequestStatus status) {}
  ;

  
  private int currentPosition;
  private int nextid = 0;

  private List<Stop> stops = new ArrayList<Stop>();

  private List<Request> requests = new ArrayList<Request>();

  private final int CAPACITY;
  private final double FUEL_COST;
  // 5 -> 25
  private final LongUnaryOperator WAIT_COST = x -> x*x;

  static final int MAX_REQUEST_ID = 1000000;
  final double DOORS_DELAY;
  final double MOVE_DELAY;

  public Path(int currentFloor, int capacity, double doors_delay, double move_delay, double fuel_cost) {
    this.currentPosition = currentFloor;
    this.stops = new ArrayList<Stop>();
    this.CAPACITY = capacity;
    this.DOORS_DELAY = doors_delay;
    this.MOVE_DELAY = move_delay;
    this.FUEL_COST = fuel_cost;
  }

  public Path(int currentFloor, int capacity, double doors_delay, double move_delay, double fuel_cost, List<Request> requests) {
    this(currentFloor, capacity, doors_delay, move_delay, fuel_cost);
    this.requests = new ArrayList<Request>(requests);
  }
  
  public synchronized void calculatePath(long now) {
    stops.clear();
    for (Request r : requests) {
      if (r.status() == RequestStatus.PICKED){ 
        calculateRequest(r, now);
      }
    }
    for (Request r : requests) {
      if (r.status() == RequestStatus.WAITING){
        calculateRequest(r, now);
      }
    }
  }

  private synchronized void calculateRequest(Request r, long now) {

    List<Stop> bestStops = new ArrayList<Stop>();
    long bestCost = Long.MAX_VALUE;

    if (r.status == RequestStatus.WAITING) {
      for (int i = 0; i <= stops.size(); i++) {
        stops.add(i, new Stop(r.from, StopType.PICKUP, r.timestamp, r.id));
  
        for (int j = i + 1; j <= stops.size(); j++) {
          stops.add(j, new Stop(r.to, StopType.DROPOFF, r.timestamp, r.id));

          long cost = this.calculateCost(now);
          if (this.checkCapacity() && cost < bestCost) {
            bestCost = cost;
            bestStops = new ArrayList<Stop>(stops);
          }
          stops.remove(j);
        }

        stops.remove(i);
      }
    } else if (r.status == RequestStatus.PICKED) {
      for (int j = 0; j <= stops.size(); j++) {
        stops.add(j, new Stop(r.to, StopType.DROPOFF, r.timestamp, r.id));

        long cost = this.calculateCost(now);
        if (this.checkCapacity() && cost < bestCost) {
          bestCost = cost;
          bestStops = new ArrayList<Stop>(stops);
        }
        stops.remove(j);
      }
    }


    stops.clear();
    stops.addAll(bestStops);
    //System.out.println("The request reached the result :" + stops);
  }

  private synchronized void copyFrom(Path path) {
    stops.clear();
    stops.addAll(path.stops);

    requests.clear();
    requests.addAll(path.requests);
  }

  public synchronized void optimizeWithShuffling(int n) {
    long now = Instant.now().getEpochSecond();

    calculatePath(now);

    List<Request> newRequestList = new ArrayList<Request>(requests);
    for (int i = 0; i < n; i++) {
      Collections.shuffle(newRequestList);
      Path newPath = new Path(currentPosition, CAPACITY, DOORS_DELAY, MOVE_DELAY, FUEL_COST, newRequestList);
      newPath.calculatePath(now);

      if (newPath.calculateCost(now) < calculateCost(now)) {
        copyFrom(newPath);
      }
    }
  }

  private synchronized long calculateFuel(List<Stop> route) {
    long fuel = 0;
    int previousFloor = currentPosition;
    for (Stop stop : route) {
      fuel += Math.abs(stop.floor - previousFloor);
      previousFloor = stop.floor;
    }
    return fuel;
  }

  private synchronized long calculateDelayCost(
      List<Stop> route, long now, LongUnaryOperator waitTimeCost) { // waitTimecost x->x
    long delayCost = 0;
    int previousFloor = currentPosition;

    for (Stop stop : route) {
      now += (long) Math.abs(stop.floor - previousFloor) * MOVE_DELAY;

      if (previousFloor != stop.floor) {
        now += DOORS_DELAY;
      }
      if (stop.type == StopType.DROPOFF) {
        delayCost += waitTimeCost.applyAsLong(now - stop.timestamp);
      }
      previousFloor = stop.floor;
    }
    return delayCost;
  }

  private synchronized long calculateCost(long now) {
    long cost = 0;
    cost += calculateFuel(stops) * FUEL_COST;
    cost += calculateDelayCost(stops, now, WAIT_COST);
    return cost;
  }

  // Used by calculatePath only!!!

  private synchronized boolean checkCapacity() {
    int inside = (int) requests.stream()
      .filter(r -> r.status() == RequestStatus.PICKED)
      .count();
    for (Stop s : stops) {
      if (s.type == StopType.PICKUP) {
        inside++;
        if (inside > CAPACITY) {
          return false;
        }
      } else if (s.type == StopType.DROPOFF) {
        inside--;
      }
    }
    return true;
  }

  public synchronized void addRequest(int sourceFloor, int destinationFloor) {
    long now = Instant.now().getEpochSecond();
    Request request = new Request(sourceFloor, destinationFloor, now, nextid++, RequestStatus.WAITING);
    nextid %= MAX_REQUEST_ID;
    requests.add(request);
  }

  public synchronized void updateFloor(int floor) {
    currentPosition = floor;
  } 

  public synchronized int reachedStop() {
    int peoplePickedUp = 0; //negative number means we dropped off more people than we picked up
    if (stops.isEmpty()) {
      return 0;
    }
    Stop lastStop = stops.get(0);

    int floor = lastStop.floor;
    currentPosition = floor; //uneeded, but why not

    while (!stops.isEmpty() && floor == stops.get(0).floor) {
      Stop topStop = stops.get(0); 
      int id = topStop.id;
      if (topStop.type == StopType.DROPOFF) {
        peoplePickedUp--;
        if (!removeRequest(id)) {
          throw new IllegalStateException(
              "Tried to remove request with id " + id + " but it does not exist.");
        }
      } else if (topStop.type == StopType.PICKUP) {
        peoplePickedUp++;
        updateRequestToPicked(id);
      }
      stops.remove(0);
    }

    return peoplePickedUp;
  }

  private synchronized void updateRequestToPicked(int id) {
    for (int i = 0; i < requests.size(); i++) {
      Request r = requests.get(i);
      if (r.id == id) {
        requests.set(i, new Request(r.from, r.to, r.timestamp, r.id, RequestStatus.PICKED));
      }
    }
  }

  public synchronized boolean removeRequest(int id) {
    return requests.removeIf(req -> req.id == id);
  }

  public synchronized boolean isEmpty() {
    return stops.isEmpty();
  }

  /**
   * Only works with non-empty paths.
   */
  public synchronized int getFront() {
    return stops.get(0).floor;
  }

  public synchronized List<Integer> getPath() {
    List<Integer> floors = new ArrayList<>();
    for (Stop stop : stops) {
      floors.add(stop.floor());
    }
    return floors;
  }

  @Override
  public synchronized String toString() {
    String msg = "";
    for (Stop s : stops) {
      msg += s.floor;
      msg += (s.type == StopType.PICKUP) ? "-PU, " : "-DO, "; // pickup-dropoff
    }
    return "Path: " + msg;
  }

  public synchronized String printAll() {
    String msg = "\nStops :\n";

    for (Stop s : stops) {
      msg += s.floor;
      msg += (s.type == StopType.PICKUP) ? "-PU, " : "-DO, "; // pickup-dropoff
    }
    msg += "\n Requests :\n";

    for (Request s : requests) {
      msg += "{"+s.from+","+s.to+","+s.status+"}";
    }
    msg += "\n";

    return msg;
  }

  public synchronized void clear() {
    stops.clear();
    requests.clear();
  }

  public synchronized long imagineRequest(int sourceFloor, int destinationFloor) {
    long now = Instant.now().getEpochSecond();

    Path copy =  new Path(currentPosition, CAPACITY, DOORS_DELAY, MOVE_DELAY, FUEL_COST);
    copy.copyFrom(this);
    copy.addRequest(sourceFloor, destinationFloor);
    copy.calculatePath(now);

    calculatePath(now); //Imagine Request can be called withoud updating the object path
    return copy.calculateCost(now) - calculateCost(now);
  }
}

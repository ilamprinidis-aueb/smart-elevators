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

  
  public int currentPosition;
  public int currentLoad; // Number of people inside
  public int nextid = 0;

  public List<Stop> stops = new ArrayList<Stop>();
  public List<Request> requests = new ArrayList<Request>();

  private final int CAPACITY;
  private final int FUEL_COST = 10;
  // 5 -> 25
  private final LongUnaryOperator WAIT_COST = x -> x*x;

  static final int MAX_REQUEST_ID = 1000000;
  static final int DOORS_DELAY = 8;
  static final int MOVE_DELAY = 5;

  public Path(int currentFloor, int capacity) {
    this.currentPosition = currentFloor;
    this.stops = new ArrayList<Stop>();
    this.CAPACITY = capacity;
  }

  public Path(int currentFloor, int capacity, List<Request> requests) {
    this.currentPosition = currentFloor;
    this.stops = new ArrayList<Stop>();
    this.CAPACITY = capacity;
    this.requests = new ArrayList<Request>(requests);
    calculatePath();
  }

  private void calculatePath() {
    stops.clear();
    for (Request r : requests) {
      this.addRequest(r);
    }
    //optimizeWithShuffling(5);
  }

  public void copyFrom(Path path) {
    stops.clear();
    stops.addAll(path.stops);

    requests.clear();
    requests.addAll(path.requests);
  }

  public void optimizeWithShuffling(int n) {
    List<Request> newRequestList = new ArrayList<Request>(requests);
    for (int i = 0; i < n; i++) {
      Collections.shuffle(newRequestList);
      Path newPath = new Path(currentPosition, CAPACITY, newRequestList);
      // System.out.println("Shuffled Request cost:" + newPath.calculateCost());
      if (newPath.calculateCost() < calculateCost()) {
        copyFrom(newPath);
      }
    }
  }

  public long calculateFuel(List<Stop> route) {
    long fuel = 0;
    int previousFloor = currentPosition;
    for (Stop stop : route) {
      fuel += Math.abs(stop.floor - previousFloor);
      previousFloor = stop.floor;
    }
    return fuel;
  }

  public long calculateDelayCost(
      List<Stop> route, LongUnaryOperator waitTimeCost) { // waitTimecost x->x
    long delayCost = 0;
    long time = Instant.now().getEpochSecond();
    int previousFloor = currentPosition;

    for (Stop stop : route) {
      time += (long) Math.abs(stop.floor - previousFloor) * MOVE_DELAY;

      if (previousFloor != stop.floor) {
        time += DOORS_DELAY;
      }
      if (stop.type == StopType.DROPOFF) {
        delayCost += waitTimeCost.applyAsLong(time - stop.timestamp);
      }
      previousFloor = stop.floor;
    }
    return delayCost;
  }

  public long calculateCost() {
    long cost = 0;
    cost += calculateFuel(stops) * FUEL_COST;
    cost += calculateDelayCost(stops, WAIT_COST);
    return cost;
  }

  // Used by calculatePath only!!!
  private long addRequest(Request r) {
    long costBefore = calculateCost();

    List<Stop> bestStops = new ArrayList<Stop>();
    long bestCost = Long.MAX_VALUE;

    if (r.status == RequestStatus.WAITING) {
      for (int i = 0; i <= stops.size(); i++) {
        stops.add(i, new Stop(r.from, StopType.PICKUP, r.timestamp, r.id));
  
        for (int j = i + 1; j <= stops.size(); j++) {
          stops.add(j, new Stop(r.to, StopType.DROPOFF, r.timestamp, r.id));

          long cost = this.calculateCost();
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

        long cost = this.calculateCost();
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

    return calculateCost() - costBefore;
  }

  private boolean checkCapacity() {
    int inside = currentLoad;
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

  public void createAndAddRequest(int sourceFloor, int destinationFloor) {
    long now = Instant.now().getEpochSecond();
    Request request = new Request(sourceFloor, destinationFloor, now, nextid++, RequestStatus.WAITING);
    nextid %= MAX_REQUEST_ID;
    requests.add(request);
    calculatePath();
  }

  public void updateFloor(int floor) {
    currentPosition = floor;
  } 

  public void reachedStop() {
    Stop lastStop = stops.get(0);

    int floor = lastStop.floor;

    while (!stops.isEmpty() && floor == stops.get(0).floor) {
      Stop topStop = stops.get(0); 
      int id = topStop.id;
      if (topStop.type == StopType.DROPOFF) {
        if (!removeRequest(id)) {
          throw new IllegalStateException(
              "Tried to remove request with id " + id + " but it does not exist.");
        }
      } else if (topStop.type == StopType.PICKUP) {
        updateRequestToPicked(id);
      }
    }
  }
  public void updateRequestToPicked(int id) {
    for (int i = 0; i < requests.size(); i++) {
      Request r = requests.get(i);
      if (r.id == id) {
        requests.add(new Request(r.from, r.to,r.timestamp, r.id, RequestStatus.PICKED));
        requests.remove(i);      
      }
    }
    calculatePath();
  }

  public boolean removeRequest(int id) {
    boolean a = requests.removeIf(req -> req.id == id);
    calculatePath();
    return a;
  }

  public int getFront() {
    return stops.get(0).floor;
  }

  public boolean empty() {
    return stops.isEmpty();
  }

  @Override
  public String toString() {
    String msg = "";
    for (Stop s : stops) {
      msg += s.floor;
      msg += (s.type == StopType.PICKUP) ? "-PU, " : "-DO, "; // pickup-dropoff
    }
    msg += ("Cost : " + calculateCost()); // pickup-dropoff
    return "Path: " + msg;
  }

  public long ImagineRequest(int sourceFloor, int destinationFloor) {
    long now = Instant.now().getEpochSecond();
    long costBefore = calculateCost();
    long bestCost = Long.MAX_VALUE;
    Request r = new Request(sourceFloor, destinationFloor, now, -1, RequestStatus.WAITING);

    for (int i = 0; i <= stops.size(); i++) {

      stops.add(i, new Stop(r.from, StopType.PICKUP, r.timestamp, r.id));

      for (int j = i + 1; j <= stops.size(); j++) {
        stops.add(j, new Stop(r.to, StopType.DROPOFF, r.timestamp, r.id));

        long cost = this.calculateCost();
        if (cost < bestCost) {
          bestCost = cost;
        }
        stops.remove(j);
      }

      stops.remove(i);
    }

    return bestCost - costBefore;
  }

  public static void main(String args[]) {
    Path myPath = new Path(1,1);
    myPath.createAndAddRequest(1,2);
    myPath.createAndAddRequest(2,3);
    myPath.createAndAddRequest(3,1);
    System.out.println(myPath);
    myPath.reachedStop();
    System.out.println(myPath);
  }
}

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

    public record Stop(int floor, StopType type, long timestamp, int requestID){};
    public record Request(int from, int to, long timestamp, int requestID){};

    public int currentPosition;
    public int currentLoad; //Number of people inside
    public int nextRequestID = 0;

    public List<Stop> stops = new ArrayList<Stop>();
    public List<Request> requests = new ArrayList<Request>();

    private final int CAPACITY;
    private final int FUEL_COST = 10;
    // 5 -> 25
    private final LongUnaryOperator WAIT_COST = x -> x;

    static final int MAX_REQUEST_ID = 1000000;
    static final int DOORS_DELAY = 8;
    static final int MOVE_DELAY = 5;

    public Path(int currentFloor, int CAPACITY) {
        this.currentPosition = currentFloor;
        this.stops = new ArrayList<Stop> ();
        this.CAPACITY = CAPACITY;
    }

    public Path(int currentFloor, int CAPACITY, List<Request> requests) {
        this.currentPosition = currentFloor;
        this.stops = new ArrayList<Stop> ();
        this.CAPACITY = CAPACITY;
        this.requests = new ArrayList<Request>(requests);        
        for (Request r : requests) {
            this.addRequest(r);
        }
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
            //System.out.println("Shuffled Request cost:" + newPath.calculateCost());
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

    public long calculateDelayCost(List<Stop> route, LongUnaryOperator waitTimeCost) { //waitTimecost x->x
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

    //Fake name, this is not optimal 
    //Requests (10,11,0), (10,9,0), (11,12,0) proves that  :(

    //Ο(n^3)
    public long addRequest(Request r) {
        requests.add(r);
        long costBefore = calculateCost();

        List<Stop> bestStops = new ArrayList<Stop>();
        long bestCost = Long.MAX_VALUE;

        for (int i = 0; i <= stops.size(); i++){
            stops.add(i, new Stop(r.from, StopType.PICKUP, r.timestamp, r.requestID));

            for (int j = i + 1; j <= stops.size(); j++){
                stops.add(j,new Stop(r.to, StopType.DROPOFF, r.timestamp, r.requestID));

                long cost = this.calculateCost();
                if (this.checkCapacity() && cost < bestCost ) {
                    bestCost = cost;
                    bestStops = new ArrayList<Stop>(stops);
                }
                stops.remove(j);
            }

            stops.remove(i);
        }
        //System.out.println("The request reached the result :" + bestStops);
        stops.clear();
        stops.addAll(bestStops);

        return calculateCost()-costBefore;
    }

    private boolean checkCapacity() {
        int inside = currentLoad;
        for (Stop s : stops) {
            if (s.type==StopType.PICKUP) {
                inside++;
                if (inside > CAPACITY) {
                    return false;
                }
            } else if (s.type==StopType.DROPOFF){
                inside--;
            }
        }
        return true;
    }

    public void printRequests() {
        for (Stop i : stops){
            System.out.println(i);
        }
    }

    public void addRequestFromElevator(int sourceFloor, int destinationFloor) {
        long now = Instant.now().getEpochSecond();
        Request request = new Request(sourceFloor, destinationFloor, now, nextRequestID++);
        nextRequestID %= MAX_REQUEST_ID;
        addRequest(request);
        requests.add(request);
        optimizeWithShuffling(5);
    }

    public void popStop() {
        int lastStop = stops.get(0).floor;
        currentPosition = lastStop;
        while(!stops.isEmpty() && lastStop == stops.get(0).floor) {
            if(stops.get(0).type == StopType.DROPOFF) {
                int id = stops.get(0).requestID;
                if(!removeRequest(id)) {
                    throw new IllegalStateException("Tried to remove request with id " + id + " but it does not exist.");
                }
            }
            stops.remove(0);
        }
    }

    public boolean removeRequest(int id) {
        return requests.removeIf(req -> req.requestID == id);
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
            msg += (s.type==StopType.PICKUP ? "-PU, " : "-DO, "); //pickup-dropoff
        }
        msg += ("Cost : " + calculateCost()); //pickup-dropoff
        return "Path: "+msg;
    }

    public static void main(String[] args) {
        Path mypath = new Path(0, 2);
        mypath.addRequestFromElevator(3, 3);
        mypath.popStop();
        System.out.println(mypath.toString());
    }

}

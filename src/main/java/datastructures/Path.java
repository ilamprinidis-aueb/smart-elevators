package datastructures;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongUnaryOperator;


public class Path {
    public enum StopType {
        PICKUP,
        DROPOFF
    }

    public record Stop(int floor, StopType type, long timestamp){};
    public record Request(int from, int to, long timestamp){};

    public int currentPosition;
    public int currentLoad; //Number of people inside
    public List<Stop> stops = new ArrayList<Stop>();

    private final int CAPACITY = 2;
    private final int FUEL_COST = 10;
    // 5 -> 25
    private final LongUnaryOperator WAIT_COST = x -> x;

    static final int DOORS_DELAY = 10;
    static final int MOVE_DELAY = 5;


    @Override
    public String toString() {
        String msg = "";
        for (Stop s : stops) {
            msg += s.floor;
            msg += (s.type==StopType.PICKUP ? "-PU, " : "-DO, "); //pickup-dropoff
        }
        return "Path: "+msg;
    }

    public Path(int currentFloor, List<Stop>stops) {
        this.currentPosition = currentFloor;
        this.stops = stops;
    }

    public Path(int currentFloor) {
        this.currentPosition = currentFloor;
        this.stops = new ArrayList<Stop> ();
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
    public static Path optimalPath(ArrayList<Request> requests  , int currentFloor) {
        Path ans = new Path(currentFloor);
        for (Request r : requests) {
            ans.addRequest(r);
        }
        return ans;
    }
/*
    public long ImagineRequest(Request r) {
        long costBefore = calculateCost();
        List<Stop> bestStops = new ArrayList<Stop>();
        long bestCost = Long.MAX_VALUE;

        for (int i = 0; i <= stops.size(); i++){
            
            stops.add(i,new Stop(r.from, StopType.PICKUP, r.timestamp));
            
            for (int j = i + 1; j <= stops.size(); j++){
                stops.add(j,new Stop(r.to, StopType.DROPOFF, r.timestamp));
                
                long cost = this.calculateCost();
                if (cost < bestCost) {
                    bestCost = cost;
                    bestStops = new ArrayList<Stop>(stops);
                }
                stops.remove(j);
            }

            stops.remove(i);
        }
        stops.clear();
        stops.addAll(bestStops);

        return calculateCost()-costBefore;
    }
*/
    //Ο(n^3)
    public long addRequest(Request r) {
        long costBefore = calculateCost();

        List<Stop> bestStops = new ArrayList<Stop>();
        long bestCost = Long.MAX_VALUE;

        for (int i = 0; i <= stops.size(); i++){
            stops.add(i, new Stop(r.from, StopType.PICKUP, r.timestamp));

            for (int j = i + 1; j <= stops.size(); j++){
                stops.add(j,new Stop(r.to, StopType.DROPOFF, r.timestamp));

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

    public static void main(String args[]) {
        long now = Instant.now().getEpochSecond();

        Path path = new Path(0);
        System.out.println(path.addRequest(new Request(1, 2, now)));
        System.out.println(path.addRequest(new Request(2, 3, now)));
        System.out.println(path.addRequest(new Request(1, 3, now)));
        System.out.println(path.addRequest(new Request(3, 1, now)));

        System.out.println(path);
    }
}

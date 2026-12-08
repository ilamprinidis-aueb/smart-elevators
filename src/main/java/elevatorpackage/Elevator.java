package elevatorpackage;
import elevatorpackage.datastructures.*;
import elevatorpackage.elevatorelements.*;

import java.io.IOException;
import java.lang.ArrayIndexOutOfBoundsException;

public class Elevator implements Runnable {

    public static enum Direction {
        UP,
        DOWN,
        IDLE
    };

    //TODO implement
    public static enum OperatingState { //NOT IMPLEMENTED 
        NORMAL,
        EMERGENCY_STOP,
        FIRE_ALARM,
        OVERLOADED
    };

    public static int oneSecond = 1000; //.sleep(1000) is equal to one second
    static double heightBetweenFloorsMeters = 3; //meters
    static int fps = 30; //how many times the elevator will change position in 1 second 

    private Cage cage; //not used
    private Motor motor;
    private Door door;
    private String elevatorID;
    private Queue<Integer> targetFloorQueue = new Queue<>();
    private volatile int floor; //last floor the elevator was
    private volatile ElevatorPosition altitude; //meters
    private volatile int targetFloor; //-1 means there is no target floor
    private volatile Direction direction;
    private volatile OperatingState operatingState;
    private volatile boolean running;
    private volatile boolean stopped;

    private ElevatorServer server;
    private CentralClient client;

    {
        floor = 0;
        altitude = new ElevatorPosition(0);
        direction = Direction.IDLE;
        operatingState = OperatingState.NORMAL;
        targetFloor = Integer.MAX_VALUE;
        stopped = true;
    }

    public static void main(String[] args) {
        try {
            Elevator myElevator = new Elevator(Double.parseDouble(args[0]),
                                        Double.parseDouble(args[1]),
                                        Double.parseDouble(args[2]),
                                        Double.parseDouble(args[3]),
                                        args[4]);
    
        } catch (ArrayIndexOutOfBoundsException e) {
            System.err.print("Not enough arguments."
                +"Elevator(width : double, length : double, height : double, speed : double, elevatorId : char).");
        }
    }
    public Elevator(double width, double length, double height, double speed, String elevatorId) {
        this.elevatorID = elevatorId;
        int port = 8081 + (int)elevatorId.charAt(0) - (int)('A');
        cage = new Cage(width, length, height);
        door = new Door();
        motor = new Motor(speed, altitude, door, oneSecond);

        server = new ElevatorServer(this, port, elevatorID);

        try{
            server.start();
        } catch (IOException e) {
            System.out.println("Elevator Server interrupted, ID: " + elevatorID);
        }

        new Thread(this).start();

        client = new CentralClient();
        // Register στην εκκίνηση
        try {
            client.registerElevator(String.valueOf(elevatorId));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void run() {
        running = true;
        while(running) {
            checkState();
        }
    }

    private void checkState() {
        switch (operatingState) {
            case NORMAL:
                normalState();
                break;
            case EMERGENCY_STOP:
                emergencyStop();
                break;
            case FIRE_ALARM:
                fireAlarm();
                break;
            case OVERLOADED:
                overloaded();
                break;
        }
    }

    private void normalState() {
        checkTargetFloor();
        move();
    }

    private void emergencyStop() {
        elevatorSleep(100);
    }

    private void fireAlarm() {
        elevatorSleep(100);
    }

    private void overloaded() {
        elevatorSleep(100);
    }

    private void checkTargetFloor() {
        //if currently there is no target floor but there are target floors in the queue
        //then the target floor becomes the front of the queue and removes this floor from the queue
        if(targetFloor == Integer.MAX_VALUE && !targetFloorQueue.empty()) {
            targetFloor = targetFloorQueue.front();
            targetFloorQueue.pop();

            if(targetFloor > floor) { //choose Direction
                stopped = false;
                direction = Direction.UP;
            }
            else if(targetFloor < floor) {
                stopped = false;
                direction = Direction.DOWN;
            }
            else { //the target floor is the current floor
                direction = Direction.IDLE;
                targetFloor = Integer.MAX_VALUE;
                if(stopped) {
                    motor.openDoors();
                }
            }
        }
        else if(targetFloor == Integer.MAX_VALUE && targetFloorQueue.empty()) {
            stopped = true;
        }
    }

    private void move() {
        switch (direction) {
            case UP:
                if(altitude.getPosition() < targetFloor * heightBetweenFloorsMeters) {
                    moveTowards(1);
                }
                else { //the Elevator reached its destination
                    reachedDestination();
                }
                break;
            case DOWN:
                if(altitude.getPosition() > targetFloor * heightBetweenFloorsMeters) {
                    moveTowards(-1);
                }
                else { //the Elevator reached its destination
                    reachedDestination();
                }
                break;
            case IDLE:
                elevatorSleep(oneSecond / 10);
                //if the elevator is IDLE it sleeps for 1/10 of a second.
                // This prevents the CPU from checking millions of times per second if a new target floor was added
                //Now it only checks 10 times per second
                break;
        }
    }

    void moveTowards(int dir) { //if dir == -1 it moves downwards, if it is 1 it moves upwards
        motor.moveElevator(dir, fps);
        updateFloor(dir);
        elevatorSleep((int) (oneSecond / fps));
    }

    private synchronized void updateFloor(int dir) {
        if(Math.abs(altitude.getPosition() - floor*heightBetweenFloorsMeters) >= heightBetweenFloorsMeters) { //if it reached a new floor, we update the floor variable
            floor += dir;
            System.out.println("Elevator " + elevatorID + " is in floor " + floor);
        }
    }

    private void reachedDestination() {
        altitude.setPosition(targetFloor * heightBetweenFloorsMeters);
        floor = targetFloor;
        targetFloor = Integer.MAX_VALUE;
        direction = Direction.IDLE;
        System.out.println("Elevator " + elevatorID + " reached destination floor " + floor);
        motor.openDoors();
    }

    private void elevatorSleep(int timeInMS) {
        try {
            Thread.sleep(timeInMS);
        } catch (InterruptedException e) {
            System.out.println("Thread interrupted");
            Thread.currentThread().interrupt();
        }
    }

    public String getElevatorID() {
        return elevatorID;
    }

    public synchronized int getFloor() {
        return floor;
    }

    public synchronized Direction getDirection() {
        return direction;
    }

    public synchronized OperatingState getOperatingState() {
        return operatingState;
    }

    public synchronized void setOperatingState(OperatingState operatingState){
        this.operatingState=operatingState;
    }

    public synchronized Door.DoorStatus getDoorStatus() {
        return door.getDoorStatus();
    }

    public synchronized void addTargetFloor(int fromFloor, int targetFloor) {
        try {
            targetFloorQueue.push(fromFloor);
            targetFloorQueue.push(targetFloor);
        }
        catch (IllegalStateException e) {
            System.out.println(e);
        }
        return;
    }

    public synchronized int getTargetFloor() {
        return targetFloor;
    }

    public synchronized boolean isRunning() {
        return running;
    }

    public synchronized double getAltitude() {
        return altitude.getPosition();
    }

    public double getSpeed() {
        return motor.getSpeed();
    }

    public synchronized String getStatus() {
        return elevatorID + " " + direction.name() + " " + door.getDoorStatus().name();
    }

    public synchronized void stop() {
        running = false;
        server.stop();
        return;
    }
}

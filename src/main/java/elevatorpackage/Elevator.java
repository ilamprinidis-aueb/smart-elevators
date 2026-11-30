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

    public static enum OperatingState {
        NORMAL,
        EMERGENCY_STOP,
        FIRE_ALARM,
        OVERLOADED
    };

    public static int oneSecond; //.sleep(1000) is equal to one second
    private static double heightBetweenFloors; //meters
    private static int fps; //how many times the elevator will change position in 1 second 
    public static int firstLetterCode; //the ascii code of 'A'

    private Cage cage;
    private Motor motor;
    private Door door;
    private char elevatorID;
    private Queue<Pair<Integer, Integer>> targetFloorQueue = new Queue<>();
    private volatile int floor; //last floor the elevator was
    private volatile double altitude; //meters
    private volatile int targetFloor; //-1 means there is no target floor
    private volatile Direction direction;
    private volatile OperatingState operatingState;
    private volatile boolean pickingUp; 
    private volatile boolean stopped;
    private volatile boolean running = true;

    private ElevatorServer server;
    private CentralClient client;

    static {
        oneSecond = 1000;
        heightBetweenFloors = 3;
        fps = 30;
        firstLetterCode = 65;
    }

    {
        floor = 0;
        altitude = 0;
        direction = Direction.IDLE;
        operatingState = OperatingState.NORMAL;
        targetFloor = Integer.MAX_VALUE;
        pickingUp = false;
        stopped = true;
    }

    public static void main(String[] args) {
        try {
            Elevator myElevator = new Elevator(Double.parseDouble(args[0]),
                                        Double.parseDouble(args[1]),
                                        Double.parseDouble(args[2]),
                                        Double.parseDouble(args[3]),
                                        args[4].charAt(0));
    
        } catch (ArrayIndexOutOfBoundsException e) {
            System.err.print("Not enough arguments."
                +"Elevator(width : double, length : double, height : double, speed : double, elevatorId : char).");
        }
    }
    public Elevator(double width, double length, double height, double speed, char elevatorId) {
        this.elevatorID = elevatorId;
        int port = 8081 + (int)elevatorId - firstLetterCode;

        cage = new Cage(width, length, height);
        motor = new Motor(speed);
        door = new Door();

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
            client.registerElevator(String.valueOf(elevatorId).toLowerCase());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void run() {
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
            if(pickingUp == false) {
                targetFloor = targetFloorQueue.front().first;
                pickingUp = true;
            }
            else {
                targetFloor = targetFloorQueue.front().second;
                targetFloorQueue.pop();
                pickingUp = false;
            }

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
                if(stopped) { //If someone calls an elevator who is already in the current floor
                    openDoors();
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
                if(altitude < targetFloor * heightBetweenFloors) {
                    moveTowards(1);
                }
                else { //the Elevator reached its destination
                    reachedDestination();
                }
                break;
            case DOWN:
                if(altitude > targetFloor * heightBetweenFloors) {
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

    public void moveTowards(int dir) { //if dir == -1 it moves downwards, if it is 1 it moves upwards
        altitude += motor.getSpeed() / fps * dir;

        if(Math.abs(altitude - floor*heightBetweenFloors) >= heightBetweenFloors) { //if it reached a new floor, we update the floor variable
            floor += dir;
            System.out.println("Elevator " + elevatorID + " is in floor " + floor);
        }

        elevatorSleep((int) (oneSecond / fps));
        //if the elevator moves 4 times in one second and its speed is 2m/s then
        //the Thread should sleep for one second / 4 each time
        //and the elevator should move 2 / 4 each time
    }

    public void reachedDestination() {
        altitude = targetFloor * heightBetweenFloors;
        floor = targetFloor;
        targetFloor = Integer.MAX_VALUE;
        direction = Direction.IDLE;
        System.out.println("Elevator " + elevatorID + " reached destination floor " + floor);
        openDoors();
    }

    private void openDoors() {
        door.setDoorStatus(Door.DoorStatus.OPENING);
        System.out.println("Elevator's doors opening");
        elevatorSleep(2 * oneSecond);

        door.setDoorStatus(Door.DoorStatus.OPEN);
        System.out.println("Elevator's doors open");
        elevatorSleep(4 * oneSecond);

        door.setDoorStatus(Door.DoorStatus.CLOSING);
        System.out.println("Elevator's doors closing");
        if(targetFloorQueue.empty()) {
            stopped = true;
        }
        elevatorSleep(2 * oneSecond);

        door.setDoorStatus(Door.DoorStatus.CLOSE);
        System.out.println("Elevator's doors close");
    }

    private void elevatorSleep(int timeInMS) {
        try {
            Thread.sleep(timeInMS);
        } catch (InterruptedException e) {
            System.out.println("Thread interrupted");
            Thread.currentThread().interrupt();
        }
    }

    public char getElevatorID() {
        return elevatorID;
    }

    public int getFloor() {
        return floor;
    }

    public Direction getDirection() {
        return direction;
    }

    public OperatingState getOperatingState() {
        return operatingState;
    }

    public void setOperatingState(OperatingState operatingState){
        this.operatingState=operatingState;
    }

    public Door.DoorStatus getDoorStatus() {
        return door.getDoorStatus();
    }

    public synchronized void addTargetFloor(int fromFloor, int targetFloor) {
        try {
            targetFloorQueue.push(new Pair<>(fromFloor, targetFloor));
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
        return altitude;
    }

    public double getSpeed() {
        return motor.getSpeed();
    }

    public String getStatus() {
        return elevatorID + " " + direction.name() + " " + door.getDoorStatus().name();
    }

    public static int getFps() {
        return fps;
    }

    public static double getHeightBetweenFloors() {
        return heightBetweenFloors;
    }

    public void stop() {
        running = false;
        server.stop();
        return;
    }
}

package elevatorpackage;
import elevatorpackage.datastructures.*;
import elevatorpackage.elevatorelements.*;

import java.io.IOException;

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
        Elevator myElevator = new Elevator(Double.parseDouble(args[0]),
                                        Double.parseDouble(args[1]),
                                        Double.parseDouble(args[2]),
                                        Double.parseDouble(args[3]),
                                        args[4].charAt(0));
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
            switch (operatingState) {
                case NORMAL:
                    checkTargetFloor();
                    move();
                    break;
                case EMERGENCY_STOP:
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        System.out.println(e);
                    }
                    break;
                case FIRE_ALARM:
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        System.out.println(e);
                    }
                    break;
                case OVERLOADED:
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        System.out.println(e);
                    }
                    break;
            }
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
                try {
                    Thread.sleep(oneSecond / 10);
                    //if the elevator is IDLE it sleeps for 1/10 of a second.
                    // This prevents the CPU from checking millions of times per second if a new target floor was added
                    //Now it only checks 10 times per second
                } catch (InterruptedException e) {
                    System.out.println("Thread interrupted");
                    Thread.currentThread().interrupt();
                    break;
                }
                break;
        }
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

    public void moveTowards(int dir) { //if dir == -1 then it moves downwards, if it is 1 it moves upwards
        altitude += motor.getSpeed() / fps * dir;
        if(Math.abs(altitude - floor*heightBetweenFloors) >= heightBetweenFloors) {
            floor += dir;
            System.out.println("Elevator " + elevatorID + " is in floor " + floor);
        }
        try {
            Thread.sleep((long) (oneSecond / fps));
            //if the elevator moves 4 times in one second and its speed is 2m/s then
            //the Thread should sleep for one second / 4 each time
            //and the elevator should move 2 / 4 each time
        } catch (InterruptedException e) {
            System.out.println("Thread interrupted");
            Thread.currentThread().interrupt();
        }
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
        try{
            door.setDoorStatus(Door.DoorStatus.OPENING);
            System.out.println("Elevator's doors opening");
            Thread.sleep(2*oneSecond);
            door.setDoorStatus(Door.DoorStatus.OPEN);
            System.out.println("Elevator's doors open");
            Thread.sleep(4*oneSecond);
            door.setDoorStatus(Door.DoorStatus.CLOSING);
            System.out.println("Elevator's doors closing");
            if(targetFloorQueue.empty()) {
                stopped = true;
            }
            Thread.sleep(2*oneSecond);
            door.setDoorStatus(Door.DoorStatus.CLOSE);
            System.out.println("Elevator's doors close");
        } catch(InterruptedException e) {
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

    public static int getFps() {
        return fps;
    }

    public double getSpeed() {
        return motor.getSpeed();
    }

    public static double getHeightBetweenFloors() {
        return heightBetweenFloors;
    }

    public String getStatus() {
        return elevatorID + " " + direction.name() + " " + door.getDoorStatus().name();
    }

    public void stop() {
        running = false;
        server.stop();
        return;
    }
}

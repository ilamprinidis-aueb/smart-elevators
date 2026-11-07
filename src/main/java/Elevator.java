import elevatorelements.*;
import datastructures.*;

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

    public static int index; //the index of the next Elevator
    private static double heightBetweenFloors; //meters
    private static double fps; //how many times the elevator will change position in 1 second 
    private static int firstLetterCode; //in order to convert index(int) to ID(char) I need the ascii code of the letter 'a'

    private Cage cage;
    private Motor motor;
    private volatile Door door;
    private char elevatorID;
    private int floor; //last floor the elevator was
    private volatile double altitude; //meters
    private Queue<Integer> targetFloorQueue = new Queue<>();
    private int targetFloor; //-1 means there is no target floor
    private volatile Direction direction;
    private volatile OperatingState operatingState;

    private boolean running = true;

    static {
        index = 0;
        firstLetterCode = 65;
        heightBetweenFloors = 3;
        fps = 4;
    }

    {
        elevatorID = (char) (firstLetterCode + index++);
        floor = 0;
        altitude = 0;
        direction = Direction.IDLE;
        operatingState = OperatingState.NORMAL;
        targetFloor = -1;
    }

    public Elevator(double width, double length, double height, double speed) {
        cage = new Cage(width, length, height);
        motor = new Motor(speed);
        door = new Door();
    }

    @Override
    public void run() {
        while(running) {
            switch (operatingState) {
                case NORMAL:
                    if(targetFloor == -1 && !targetFloorQueue.empty()) {
                        targetFloor = targetFloorQueue.front();
                        targetFloorQueue.pop();
                        if(targetFloor > floor) {
                            direction = Direction.UP;
                        }
                        else {
                            direction = Direction.DOWN;
                        }
                    }
                    else if(targetFloor == -1 && targetFloorQueue.empty()) {
                        direction = Direction.IDLE;
                    }
                    move();
                    break;
                case EMERGENCY_STOP:
                    break;
                case FIRE_ALARM:
                    break;
                case OVERLOADED:
                    break;
            }
        }
    }

    public void move() {
        switch (direction) {
            case UP:
                if(altitude < targetFloor * heightBetweenFloors) {
                    altitude += motor.getSpeed() / fps;
                    try {
                        Thread.sleep((long) (1000 / fps)); // 1000 = 1 second
                    } catch (InterruptedException e) {
                        System.out.println("Thread interrupted");
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                else {
                    altitude = targetFloor * heightBetweenFloors;
                    floor = targetFloor;
                    targetFloor = -1;
                }
                break;
            case DOWN:
                if(altitude > targetFloor * heightBetweenFloors) {
                    altitude -= motor.getSpeed() / fps;
                    try {
                        Thread.sleep((long) (1000 / fps)); // 1000 = 1 second
                    } catch (InterruptedException e) {
                        System.out.println("Thread interrupted");
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                else {
                    altitude = targetFloor * heightBetweenFloors;
                    floor = targetFloor;
                    targetFloor = -1;
                }
                break;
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

    public void setTargetFloor(int targetFloor) {
        try {
            targetFloorQueue.push(targetFloor);
        }
        catch (IllegalStateException e) {
            System.out.println(e);
        }
        return;
    }

    public void stop() {
        running = false;
        return;
    }
}

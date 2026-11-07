import elevatorelements.*;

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

    private volatile Cage cage;
    private volatile Motor motor;
    private volatile Door door;
    private volatile char elevatorID;
    private volatile int floor; //last floor the elevator was
    private volatile double altitude; //meters
    public volatile int targetFloor;
    private volatile Direction direction;
    private volatile OperatingState operatingState;

    public boolean running = true;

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
    }

    public Elevator(double width, double length, double height, double speed) {
        cage = new Cage(width, length, height);
        motor = new Motor(speed);
        door = new Door();
    }

    @Override
    public void run() {
        while(running) {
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
                        direction = Direction.IDLE;
                        floor = targetFloor;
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
                        direction = Direction.IDLE;
                        floor = targetFloor;
                    }
                    break;
            }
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
        this.targetFloor = targetFloor;
        if(targetFloor > floor) {
            direction = Direction.UP;
        }
        else {
            direction = Direction.DOWN;
        }
        return;
    }
}

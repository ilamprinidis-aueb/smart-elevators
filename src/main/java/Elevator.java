import elevatorelements.*;

public class Elevator {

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
    private static int firstLetterCode; //in order to convert index(int) to ID(char) I need the ascii code of the letter 'a'

    private Cage cage;
    private Motor motor;
    private Door door;
    private char elevatorID;
    private int floor;
    private Direction direction;
    private OperatingState operatingState;

    static {
        index = 0;
        firstLetterCode = 65;
    }

    {
        elevatorID = (char) (firstLetterCode + index++);
        floor = 0;
        direction = Direction.IDLE;
        operatingState = OperatingState.NORMAL;
    }

    public Elevator(double width, double length, double height, double speed) {
        cage = new Cage(width, length, height);
        motor = new Motor(speed);
        door = new Door();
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
}

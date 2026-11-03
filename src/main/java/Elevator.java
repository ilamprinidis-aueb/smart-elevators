import elevatorelements.*;

public class Elevator {

    public static final enum Direction = {
        UP,
        DOWN,
        IDLE
    }

    public static final enum OperatingState  = {
        NORMAL,
        EMERGENCY_STOP,
        FIRE_ALARM,
        OVERLOADED
    }

    public static int numberOfElevators;
    private static int firstLetterCode;

    Cage cage;
    Motor motor;
    Door door;
    char elevatorID;
    int floor;
    Direction direction;
    OperatingState operatingState;

    static {
        numberOfElevators = 0;
        firstLetterCode = 65;
        floor = 0;
    }

    {
        elevatorID = (char) (firstLetterCode + numberOfElevators++);
    }

    public Elevator(double width, double length, double height, Direction direction, OperatingState opertaingState) {
        cage = new Cage(width, length, height);
        motor = new Motor();
        door = new Door();

        this.direction = direction;
        this.operatingState = operatingState;
    }
}
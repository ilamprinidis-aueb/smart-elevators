package elevatorpackage.elevatorelements;

/**
 * 
 * ElevatorPosition
 * Class holding the variable value of a double.
 * Used to be able to pass the value as a reference and not as a copy.
 */
public class ElevatorPosition {
    private volatile double position;

    public ElevatorPosition(double startingPosition) {
        position = startingPosition;
    }

    public synchronized double getPosition() {
        return position;
    }

    public synchronized void changePosition(double distance) {
        position += distance;
    }

    public synchronized void setPosition(double position) {
        this.position = position;
    }
}

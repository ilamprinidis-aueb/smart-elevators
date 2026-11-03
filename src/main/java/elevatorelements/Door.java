package elevatorelements;

public class Door {

    public static enum DoorStatus {
        OPEN, 
        CLOSE, 
        OPENING, 
        CLOSING
    };

    private DoorStatus doorStatus;

    public Door() {
        doorStatus = DoorStatus.CLOSE;
    }

    public DoorStatus getDoorStatus() {
        return doorStatus;
    }
}
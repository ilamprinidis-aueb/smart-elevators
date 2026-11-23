package elevatorpackage.elevatorelements;

public class Door {

    public static enum DoorStatus {
        OPEN, 
        CLOSE, 
        OPENING, 
        CLOSING
    };

    private volatile DoorStatus doorStatus;

    public Door() {
        doorStatus = DoorStatus.CLOSE;
    }

    public synchronized DoorStatus getDoorStatus() {
        return doorStatus;
    }

    public synchronized void setDoorStatus(DoorStatus doorStatus) {
        this.doorStatus = doorStatus;
    }
}
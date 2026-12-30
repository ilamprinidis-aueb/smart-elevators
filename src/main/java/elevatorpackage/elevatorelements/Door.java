package elevatorpackage.elevatorelements;

public class Door {

  public static enum DoorStatus {
    OPEN,
    CLOSE,
    OPENING,
    CLOSING
  };

  private volatile DoorStatus doorStatus;
  public final double DOORS_OPEN_DELAY, DOORS_CLOSE_DELAY;

  public Door(double doors_open_delay, double doors_close_delay) {
    doorStatus = DoorStatus.CLOSE;
    DOORS_OPEN_DELAY = doors_open_delay;
    DOORS_CLOSE_DELAY = doors_close_delay;
  }

  public synchronized DoorStatus getDoorStatus() {
    return doorStatus;
  }

  public synchronized void setDoorStatus(DoorStatus doorStatus) {
    this.doorStatus = doorStatus;
  }
}

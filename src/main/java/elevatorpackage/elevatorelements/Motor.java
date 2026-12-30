package elevatorpackage.elevatorelements;

/**
 * Motor The motor is tasked with 1. Opening and closing the doors 2. moving the elevator and
 * changing its position
 */
public class Motor {
  public static enum MotorStatus {
    ON,
    OFF
  };

  private double speed; // m/s
  private volatile MotorStatus motorStatus;
  private volatile ElevatorPosition position;
  private volatile Door door;
  private String elevatorID;
  int oneSecond;

  public Motor(double speed, ElevatorPosition position, Door door, int oneSecond, String elevatorID) {
    this.speed = speed;
    this.position = position;
    this.door = door;
    this.oneSecond = oneSecond;
    this.elevatorID = elevatorID;
    motorStatus = MotorStatus.ON;
  }

  public void moveElevator(int dir, double dtSeconds) {
    if (motorStatus == MotorStatus.OFF) {
    return;
  }
    position.changePosition(speed * dtSeconds * dir);
    // if the elevator moves fps times in one second and its speed is speedm/s then
    // the elevator should move speed / fps each time
    // if dir == -1 : it moves downwards
    // if dir == 1 : it moves upwards
  }

  public void openDoor() {
    if(door.getDoorStatus() != Door.DoorStatus.CLOSE) {
      throw new IllegalStateException("Door not close");
    }
    try {
      door.setDoorStatus(Door.DoorStatus.OPENING);
      System.out.println("Elevator " + elevatorID + " door opening");
      
      Thread.sleep((long) (door.DOORS_OPEN_DELAY * oneSecond));

      door.setDoorStatus(Door.DoorStatus.OPEN);
      System.out.println("Elevator's " + elevatorID + " doors open");
    } catch (InterruptedException e) {
      System.out.println("Thread interrupted");
      Thread.currentThread().interrupt();
    }
  }

  public void closeDoor() {
    if(door.getDoorStatus() != Door.DoorStatus.OPEN) {
      throw new IllegalStateException("Door not open");
    }
    try {
      door.setDoorStatus(Door.DoorStatus.CLOSING);
      System.out.println("Elevator " + elevatorID + " door closing");
      
      Thread.sleep((long) (door.DOORS_CLOSE_DELAY * oneSecond));

      door.setDoorStatus(Door.DoorStatus.CLOSE);
      System.out.println("Elevator " + elevatorID + " doors close");
    } catch (InterruptedException e) {
      System.out.println("Thread interrupted");
      Thread.currentThread().interrupt();
    } 
  }

  public double getSpeed() {
    return speed;
  }

  public synchronized void setMotorStatus(MotorStatus motorStatus) {
    this.motorStatus = motorStatus;
  }

  public synchronized MotorStatus getMotorStatus() {
    return motorStatus;
  }
}

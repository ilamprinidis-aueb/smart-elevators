package elevatorpackage;

import datastructures.*;
import elevatorpackage.elevatorelements.*;

import java.io.IOException;

public class Elevator implements Runnable {

  public static enum Direction {
    UP,
    DOWN,
    IDLE
  };

  // TODO implement
  public static enum OperatingState { // NOT IMPLEMENTED
    NORMAL,
    EMERGENCY_STOP,
    FIRE_ALARM,
    OVERLOADED,
    NO_POWER
  };

  public record ElevatorStatusResponse(
      String elevatorId,
      String operatingState,
      int currentFloor,
      String direction,
      String doorState) {}

  public record ElevatorRequest(int sourceFloor, int destinationFloor) {}

  public final int CAPACITY;
  public static int oneSecond = 1000; // .sleep(1000) is equal to one second
  static double heightBetweenFloorsMeters = 3; // meters
  static int fps = 30; // how many times the elevator will change position in 1 second

  Cage cage; // not used
  Motor motor;
  Door door;
  String elevatorID;
  // private Queue<Integer> targetFloorQueue = new Queue<>();
  private Path elevatorPath;
  private SafetyController safety;
  volatile int floor; // last floor the elevator was
  volatile ElevatorPosition altitude; // meters
  volatile int targetFloor; // -1 means there is no target floor
  volatile Direction direction;
  volatile OperatingState operatingState;
  volatile boolean running;
  volatile boolean stopped;

  private ElevatorServer server;
  private CentralClient client;

  {
    floor = 0;
    altitude = new ElevatorPosition(0);
    direction = Direction.IDLE;
    operatingState = OperatingState.NORMAL;
    targetFloor = Integer.MAX_VALUE;
    stopped = true;
  }

  public static void main(String[] args) {
    try {
      Elevator myElevator =
          new Elevator(
              Double.parseDouble(args[0]),
              Double.parseDouble(args[1]),
              Double.parseDouble(args[2]),
              Double.parseDouble(args[3]),
              args[4],
              Integer.parseInt(args[5]),
            0,
          10);
    } catch (ArrayIndexOutOfBoundsException e) {
      System.err.print(
          "Not enough arguments.Elevator(width : double, length : double, height : double, speed :"
              + " double, elevatorId : char, CAPACITY : int)");
    }
  }

  public Elevator(
      double width, double length, double height, double speed, String elevatorId, int CAPACITY, int minFloor, int maxFloor) {
      //προσεθεσα ορισματα αλλα καπως πρεπει να ξερει και ποσους οροφους εχει, μπορει και να πρεπει να μπει αλλου. Για Δημητρη
    this.elevatorID = elevatorId;
    int port = 8081 + (int) elevatorId.charAt(0) - (int) ('A');
    cage = new Cage(width, length, height);
    door = new Door();
    motor = new Motor(speed, altitude, door, oneSecond);
    this.CAPACITY = CAPACITY;
    elevatorPath = new Path(floor, CAPACITY);
    this.safety = new SafetyController(this, minFloor, maxFloor);
    server = new ElevatorServer(this, port, elevatorID);

    try {
      server.start();
    } catch (IOException e) {
      System.out.println("Elevator Server interrupted, ID: " + elevatorID);
    }

    new Thread(this).start();

    client = new CentralClient();
    // Register στην εκκίνηση
    try {
      client.registerElevator(elevatorId);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public void run() {
    running = true;
    while (running) {
      checkState();
    }
  }

  private void checkState() {
  switch (operatingState) {
    case NORMAL:
      normalState();
      break;
    case EMERGENCY_STOP:
      emergencyStop();
      break;
    case FIRE_ALARM:
      fireAlarm();
      break;
    case OVERLOADED:
      overloaded();
      break;
    case NO_POWER:
      noPower();
      break;
  }
}

  private void normalState() {
    checkTargetFloor();
    move();
  }

  private void emergencyStop() {
  safety.handleEmergencyStop();
  elevatorSleep(100);
}

private void fireAlarm() {
  safety.handleFireAlarm();
  if (safety.isFireAlarmLocked()) {
    elevatorSleep(100);
  }
}

private void noPower() {
  safety.handleNoPower();
  elevatorSleep(100);
}

private void overloaded() {
  elevatorSleep(100);
}

  private void checkTargetFloor() {
    // if currently there is no target floor but there are target floors in the queue
    // then the target floor becomes the front of the queue and removes this floor from the queue
    if (targetFloor == Integer.MAX_VALUE && !elevatorPath.empty()) {
      targetFloor = elevatorPath.getFront();
      elevatorPath.popStop();

      if (targetFloor > floor) { // choose Direction
        stopped = false;
        direction = Direction.UP;
      } else if (targetFloor < floor) {
        stopped = false;
        direction = Direction.DOWN;
      } else { // the target floor is the current floor
        direction = Direction.IDLE;
        targetFloor = Integer.MAX_VALUE;
        if (stopped) {
          openDoorsSafely();
        }
      }
    } else if (targetFloor == Integer.MAX_VALUE && elevatorPath.empty()) {
      stopped = true;
    }
  }

  private void move() {
    switch (direction) {
      case UP:
        if (altitude.getPosition() < targetFloor * heightBetweenFloorsMeters) {
          moveTowards(1);
        } else { // the Elevator reached its destination
          reachedDestination();
        }
        break;
      case DOWN:
        if (altitude.getPosition() > targetFloor * heightBetweenFloorsMeters) {
          moveTowards(-1);
        } else { // the Elevator reached its destination
          reachedDestination();
        }
        break;
      case IDLE:
        elevatorSleep(oneSecond / 10);
        // if the elevator is IDLE it sleeps for 1/10 of a second.
        // This prevents the CPU from checking millions of times per second if a new target floor
        // was added
        // Now it only checks 10 times per second
        break;
    }
  }

  void moveTowards(int dir) { // if dir == -1 it moves downwards, if it is 1 it moves upwards
    if (!safety.assertSafeToMove(dir)) {
    return;
    }
    motor.moveElevator(dir, fps);
    updateFloor(dir);
    elevatorSleep((int) (oneSecond / fps));
  }

  private synchronized void updateFloor(int dir) {
    if (Math.abs(altitude.getPosition() - floor * heightBetweenFloorsMeters)
        >= heightBetweenFloorsMeters) { // if it reached a new floor, we update the floor variable
      floor += dir;
      System.out.println("Elevator " + elevatorID + " is in floor " + floor);
    }
  }

  private void reachedDestination() {
    altitude.setPosition(targetFloor * heightBetweenFloorsMeters);
    floor = targetFloor;
    targetFloor = Integer.MAX_VALUE;
    direction = Direction.IDLE;
    System.out.println("Elevator " + elevatorID + " reached destination floor " + floor);
    openDoorsSafely();
  }

  private void elevatorSleep(int timeInMS) {
    try {
      Thread.sleep(timeInMS);
    } catch (InterruptedException e) {
      System.out.println("Thread interrupted");
      Thread.currentThread().interrupt();
    }
  }

  public synchronized ElevatorStatusResponse getElevatorStatus() {
    return new ElevatorStatusResponse(
        elevatorID, operatingState.name(), floor, direction.name(), door.getDoorStatus().name());
  }

  public synchronized void setOperatingState(OperatingState operatingState) {
    this.operatingState = operatingState;
  }

  public synchronized void addRequest(ElevatorRequest elevatorRequest) {
    if (!safety.canAcceptRequest(elevatorRequest)) {
    return;
    }
    try {
      /*
      targetFloorQueue.push(elevatorRequest.sourceFloor);
      targetFloorQueue.push(elevatorRequest.destinationFloor);
      */
      elevatorPath.addRequestFromElevator(
          elevatorRequest.sourceFloor, elevatorRequest.destinationFloor);
    } catch (IllegalStateException e) {
      System.out.println(e);
    }
    return;
  }
  private void openDoorsSafely() {
    safety.assertSafeToOpenDoors();
    motor.openDoors();
  }

  public synchronized long checkRequestCost(ElevatorRequest elevatorRequest) {
    return elevatorPath.ImagineRequest(
        elevatorRequest.sourceFloor, elevatorRequest.destinationFloor);
  }

  synchronized void clearStops() {
    targetFloor = Integer.MAX_VALUE;
    while (!elevatorPath.empty()) {
      elevatorPath.popStop();
    }
  }

  public synchronized void resetSafety() {
    safety.reset();
  }

  public synchronized void stop() {
    running = false;
    server.stop();
    return;
  }
}

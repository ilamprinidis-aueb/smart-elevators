package elevatorpackage;

import datastructures.Path;
import datastructures.Pair;
import elevatorpackage.elevatorelements.*;

import java.io.IOException;
import java.time.Instant;

public class Elevator implements Runnable {

  public static enum Direction {
    UP,
    DOWN,
    IDLE
  };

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

  public static int oneSecond = 1000; // .sleep(1000) is equal to one second
  public final static double e = 0.05;
  public final static double heightBetweenFloorsMeters = 3; // meters
  public final static int fps = 100; // how many times the elevator will change position in 1 second

  public final int CAPACITY;

  Cage cage; // not used
  Motor motor;
  Door door;
  String elevatorID;
  int port;
  private Path elevatorPath;
  private SafetyController safety;
  volatile int floor; // last floor the elevator was
  volatile ElevatorPosition altitude; // meters
  volatile int targetFloor; // MAX_VALUE means there are no target floors
  volatile Direction direction;
  volatile OperatingState operatingState;
  volatile boolean running;

  private ElevatorServer server;
  private CentralClient client;

  {
    floor = 0;
    altitude = new ElevatorPosition(0);
    direction = Direction.IDLE;
    operatingState = OperatingState.NORMAL;
    targetFloor = Integer.MAX_VALUE;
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
              Integer.parseInt(args[5]));
        myElevator.elevatorStart();
    } catch (ArrayIndexOutOfBoundsException e) {
      System.err.print(
          "Not enough arguments.Elevator(width : double, length : double, height : double, speed :"
              + " double, elevatorId : char, CAPACITY : int, minFloor : int, maxFloor : int)");
    } catch (NumberFormatException e) {
      System.err.print(e);
    }
  }

  public Elevator(
      double width, double length, double height, double speed, String elevatorId, int CAPACITY) {
    this.elevatorID = elevatorId;
    port = 8081 + (int) elevatorId.charAt(0) - (int) ('A');
    cage = new Cage(width, length, height);
    door = new Door();
    motor = new Motor(speed, altitude, door, oneSecond);
    this.CAPACITY = CAPACITY;
    elevatorPath = new Path(floor, CAPACITY);
  }

  public void elevatorStart() {
    server = new ElevatorServer(this, port, elevatorID);
    try {
      server.start();
    } catch (IOException e) {
      System.out.println("\nElevator Server interrupted, ID: " + elevatorID);
      return;
    }

    running = true;
    new Thread(this).start();

    client = new CentralClient();
    // Register elevator
    try {
      Pair<Integer, Integer> p = client.registerElevator(elevatorID);
      if(p == null) {
        this.safety = new SafetyController(this, 0, 20);
      } else {
        this.safety = new SafetyController(this, p.first, p.second);
      }
    } catch (InterruptedException e) {
      System.out.println("Couldn't register elevator " + elevatorID);
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public void run() {
    while (running && !Thread.currentThread().isInterrupted()) {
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
    boolean arrived;
    synchronized (this) {
      checkTargetFloor();
      arrived = checkDirection();
    }
    if (arrived) {
      openDoorsSafely();
    } else {
      move();
    }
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
    if (!elevatorPath.isEmpty()) {
      targetFloor = elevatorPath.getFront();
    } else {
      targetFloor = Integer.MAX_VALUE;
    }
  }

  private boolean checkDirection(){
    if (targetFloor != Integer.MAX_VALUE){
      if(Math.abs(targetFloor * heightBetweenFloorsMeters - altitude.getPosition()) < e) {
        reachedDestination();
        return true;
      } else if (targetFloor * heightBetweenFloorsMeters > altitude.getPosition()) {
        direction = Direction.UP;
      } else {
        direction = Direction.DOWN;
      }
    } else {
      direction = Direction.IDLE;
    }
    return false;
  }

  private void move() {
    switch (direction) {
      case UP:
        if (altitude.getPosition() < targetFloor * heightBetweenFloorsMeters) {
          moveTowards(1);
        }
        break;
      case DOWN:
        if (altitude.getPosition() > targetFloor * heightBetweenFloorsMeters) {
          moveTowards(-1);
        }
        break;
      case IDLE:
        elevatorSleep((int) oneSecond / fps);
        // if the elevator is IDLE it sleeps for 1/fps of a second.
        // This prevents the CPU from checking millions of times per second if a new target floor
        // was added
        // Now it only checks fps times per second
        break;
    }
  }

  void moveTowards(int dir) { // if dir == -1 it moves downwards, if it is 1 it moves upwards
    if (!safety.assertSafeToMove(dir)) {
      elevatorSleep(100);
      return;
    }
    motor.moveElevator(dir, fps);
    if(targetFloor != Integer.MAX_VALUE) {
      double target = targetFloor * heightBetweenFloorsMeters;
      if (dir * (altitude.getPosition() - target) >= 0) {
        altitude.setPosition(target);
      }
    }
    updateFloor(dir);
    elevatorSleep((int) (oneSecond / fps));
  }

  private synchronized void updateFloor(int dir) {
    if (Math.abs(altitude.getPosition() - floor * heightBetweenFloorsMeters)
        >= heightBetweenFloorsMeters) { // if it reached a new floor, we update the floor variable
      floor += dir;
      elevatorPath.updateFloor(floor);
      System.out.println("Elevator " + elevatorID + " is in floor " + floor);
    }
  }

  private void reachedDestination() {
    altitude.setPosition(targetFloor * heightBetweenFloorsMeters);
    floor = targetFloor;
    targetFloor = Integer.MAX_VALUE;
    direction = Direction.IDLE;
    System.out.println("\nElevator " + elevatorID + " reached destination floor " + floor);
    elevatorPath.reachedStop();
  }

  private void elevatorSleep(int timeInMS) {
    try {
      Thread.sleep(timeInMS);
    } catch (InterruptedException e) {
      System.out.println("\nThread interrupted");
      Thread.currentThread().interrupt();
    }
  }

  public synchronized ElevatorStatusResponse getElevatorStatus() {
    return new ElevatorStatusResponse(
        elevatorID, operatingState.name(), floor, direction.name(), door.getDoorStatus().name());
  }

  public void setOperatingState(OperatingState operatingState) {
    this.operatingState = operatingState;
  }

  public synchronized boolean addRequest(ElevatorRequest elevatorRequest) {
    if (!safety.canAcceptRequest(elevatorRequest)) {
      return false;
    }
    elevatorPath.addRequest(
          elevatorRequest.sourceFloor, elevatorRequest.destinationFloor);
    elevatorPath.calculatePath(Instant.now().getEpochSecond());
    System.out.println("\nNew request added!, the path is:");
    System.out.println(elevatorPath.printAll());
    return true;
  }
  private void openDoorsSafely() {
    safety.assertSafeToOpenDoors();
    motor.openDoors();
  }

  public synchronized long checkRequestCost(ElevatorRequest elevatorRequest) {
    if (!safety.canAcceptRequest(elevatorRequest)) {
      return Long.MAX_VALUE;   // means "this elevator can't take it"
    }
    return elevatorPath.imagineRequest(
        elevatorRequest.sourceFloor(), elevatorRequest.destinationFloor());
  }

  synchronized void clearStops() {
    targetFloor = Integer.MAX_VALUE;
    elevatorPath.clear();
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

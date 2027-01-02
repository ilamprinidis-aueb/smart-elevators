package elevatorpackage;

import datastructures.Path;
import datastructures.Pair;

import elevatorpackage.elevatorelements.Door;
import elevatorpackage.elevatorelements.Motor;
import elevatorpackage.elevatorelements.Cage;
import elevatorpackage.elevatorelements.ElevatorPosition;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.time.Duration;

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
    OVERLOADED,
    NO_POWER
  };

  public record ElevatorStatusResponse(
      String elevatorId,
      String operatingState,
      int currentFloor,
      String direction,
      String doorState,
      Double currentWeightKg,
      List<Integer> nextStops) {}

  public record ElevatorRequest(int sourceFloor, int destinationFloor) {}

  public static int oneSecond = 1000; // .sleep(1000) is equal to one second
  public static int fps = 25; // how many times the elevator will change position in 1 second
  public final static double ARRIVAL_TOLERANCE_METERS = 0.05;
  public final static double heightBetweenFloorsMeters = 3; // meters

  public final int CAPACITY;
  public final double FUEL_COST = 5;
  public final double WAIT_DELAY = 4;
  public final double ONE_PERSON_WEIGHT = 70; //kg
  int peopleInside = 0;
  double weightInKg = 0;

  Cage cage; // not used
  Motor motor;
  Door door;
  String elevatorID;
  int port;
  private Path elevatorPath;
  private volatile SafetyController safety;
  volatile int floor; // last floor the elevator was
  volatile ElevatorPosition altitude; // meters
  volatile int targetFloor; // MAX_VALUE means there are no target floors
  volatile Direction direction;
  volatile OperatingState operatingState;
  volatile boolean running;
  Instant last = Instant.now();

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
    door = new Door(2, 2);
    motor = new Motor(speed, altitude, door, oneSecond, elevatorId);
    this.CAPACITY = CAPACITY;
    double doors_delay = door.DOORS_OPEN_DELAY + door.DOORS_CLOSE_DELAY + WAIT_DELAY;
    elevatorPath = new Path(floor, CAPACITY, doors_delay, heightBetweenFloorsMeters / motor.getSpeed(), FUEL_COST);
  }

  public void elevatorStart() {
    server = new ElevatorServer(this, port, elevatorID);
    try {
      server.start();
    } catch (IOException e) {
      System.out.println("\nElevator Server interrupted, ID: " + elevatorID + " " + e);
      return;
    }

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
      return;
    }

    running = true;
    new Thread(this).start();
  }

  @Override
  public void run() {
    while (running && !Thread.currentThread().isInterrupted()) {
      try {
        checkState();
      } catch (IllegalStateException e) {
        System.out.println("Elevator " + elevatorID + ": " + e.getMessage());
        operatingState = OperatingState.EMERGENCY_STOP;
      }
      last = Instant.now();
      elevatorSleep(oneSecond / fps);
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
  }

  private void fireAlarm() {
    safety.handleFireAlarm();
  }

  private void noPower() {
    safety.handleNoPower();
  }

  private void overloaded() {
    //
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
      if(Math.abs(targetFloor * heightBetweenFloorsMeters - altitude.getPosition()) < ARRIVAL_TOLERANCE_METERS) {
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
    if(direction != Direction.IDLE) {
      moveTowards(direction == Direction.UP ? 1 : -1);
    }
  }

  void moveTowards(int dir) { // if dir == -1 it moves downwards, if it is 1 it moves upwards
    if (!safety.assertSafeToMove(dir)) {
      return;
    }
    Instant now = Instant.now();
    double dtSeconds = Duration.between(last, now).toNanos() / 1_000_000_000.0 * 1000 / oneSecond;
    motor.moveElevator(dir, dtSeconds);
    checkLimits();
    double target = targetFloor * heightBetweenFloorsMeters;
    if (dir * (altitude.getPosition() - target) >= 0) {
      altitude.setPosition(target);
    }
    updateFloor(dir);
  }

  private void checkLimits() {
    if(altitude.getPosition() > safety.maxFloor * heightBetweenFloorsMeters) {
      altitude.setPosition(safety.maxFloor * heightBetweenFloorsMeters);
    } else if(altitude.getPosition() < safety.minFloor * heightBetweenFloorsMeters) {
      altitude.setPosition(safety.minFloor * heightBetweenFloorsMeters);
    }
  }

  public synchronized void updateFloor(int dir) {
    while (dir * (altitude.getPosition() - floor * heightBetweenFloorsMeters)
      >= heightBetweenFloorsMeters) { // if it reached a new floor, we update the floor variable
      floor += dir;
      elevatorPath.updateFloor(floor);
      System.out.println("Elevator " + elevatorID + " is in floor " + floor + " with " + peopleInside + " people inside");
    }
  }

  private void reachedDestination() {
    altitude.setPosition(targetFloor * heightBetweenFloorsMeters);
    floor = targetFloor;
    targetFloor = Integer.MAX_VALUE;
    direction = Direction.IDLE;
    System.out.println("Elevator " + elevatorID + " reached destination floor " + floor);
    peopleInside += elevatorPath.reachedStop();
    weightInKg = peopleInside * ONE_PERSON_WEIGHT;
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
        elevatorID, operatingState.name(), floor, direction.name(), door.getDoorStatus().name(), weightInKg, elevatorPath.getPath());
  }

  public void setOperatingState(OperatingState operatingState) {
    this.operatingState = operatingState;
  }

  public synchronized boolean addRequest(ElevatorRequest elevatorRequest) {
    if (safety == null || !safety.canAcceptRequest(elevatorRequest)) {
      System.out.println("Elevator " + elevatorID + " can't accept request due to safety reasons");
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
    motor.openDoor();
    elevatorSleep((int) (WAIT_DELAY * oneSecond));
    motor.closeDoor();
  }

  public synchronized long checkRequestCost(ElevatorRequest elevatorRequest) {
    if (safety == null || !safety.canAcceptRequest(elevatorRequest)) {
      System.out.println("Elevator " + elevatorID + " can't accept request due to safety reasons");
      return Long.MAX_VALUE;   // means "this elevator can't take it"
    }
    return elevatorPath.imagineRequest(
        elevatorRequest.sourceFloor(), elevatorRequest.destinationFloor());
  }

  synchronized void clearStops() {
    targetFloor = Integer.MAX_VALUE;
    peopleInside = 0;
    weightInKg = 0;
    elevatorPath.clear();
  }

  synchronized void setEvacuationTarget(int floor, Direction dir) {
    this.targetFloor = floor;
    this.direction = dir;
  }

  public synchronized void resetSafety() {
    safety.reset();
  }

  public synchronized void stop() {
    if(!running) {
      return;
    }
    try {
      client.unregisterElevator(elevatorID);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      System.out.println(e);
    } finally {
      running = false;
      server.stop();
    }
  }
}

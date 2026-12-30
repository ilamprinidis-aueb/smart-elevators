package elevatorpackage;

import elevatorpackage.elevatorelements.Door;
import elevatorpackage.elevatorelements.Motor;

public class SafetyController {

  private static final double ALIGNMENT_TOLERANCE_METERS = 0.05;
  private static final int EVACUATION_FLOOR = 0;

  private final Elevator elevator;
  final int minFloor;
  final int maxFloor;
  int peopleInside;

  private volatile boolean fireAlarmInitialized = false;
  private volatile boolean fireAlarmLocked = false;
  private volatile boolean emergencyNotified = false;
  private volatile boolean noPowerNotified = false;
  private volatile String lastError = null;

  public SafetyController(Elevator elevator, int minFloor, int maxFloor) {
    if (minFloor > maxFloor) {
      throw new IllegalArgumentException("minFloor cannot be greater than maxFloor.");
    }
    this.elevator = elevator;
    this.minFloor = minFloor;
    this.maxFloor = maxFloor;
  }

  // 1. SAFETY CHAIN (EN 81-20)


  /**
   * Central check before every motor movement step.
   * If even one condition fails, cuts motor power (MotorStatus.OFF).
   */
  public boolean assertSafeToMove(int dir) {
    // 1. Operating state check (movement allowed only in NORMAL and FIRE_ALARM before lock)
    if (elevator.operatingState != Elevator.OperatingState.NORMAL
        && elevator.operatingState != Elevator.OperatingState.FIRE_ALARM
        || fireAlarmLocked) {
      cutMotorPower("Movement blocked due to state: " + elevator.operatingState);
      return false;
    }

    // 2. Door check: power is forbidden if not CLOSE
    if (elevator.door.getDoorStatus() != Door.DoorStatus.CLOSE) {
      cutMotorPower(
          "Motor blocked: Door is not closed ("
              + elevator.door.getDoorStatus()
              + ").");
      return false;
    }

    // 3. Shaft limit switches check (Shaft Limits)
    if (!checkShaftLimits(dir)) {
      return false;
    }

    elevator.motor.setMotorStatus(Motor.MotorStatus.ON);
    return true;
  }

  /**
   * Check before opening doors.
   * Throws IllegalStateException if the car is not aligned or is moving.
   */
  public void assertSafeToOpenDoors() {
    if (elevator.direction != Elevator.Direction.IDLE) {
      throw new IllegalStateException(
          "Opening doors is forbidden while the elevator is moving (direction="
              + elevator.direction
              + ").");
    }

    if (!isAlignedWithFloor()) {
      double expectedAltitude = elevator.floor * Elevator.heightBetweenFloorsMeters;
      throw new IllegalStateException(
          String.format(
              "Opening doors is forbidden: car is not aligned "
                  + "(altitude=%.3fm, floor=%d -> %.3fm).",
              elevator.altitude.getPosition(), elevator.floor, expectedAltitude));
    }
  }

  public boolean isAlignedWithFloor() {
    double currentAlt = elevator.altitude.getPosition();
    double floorAlt = elevator.floor * Elevator.heightBetweenFloorsMeters;
    return Math.abs(currentAlt - floorAlt) <= ALIGNMENT_TOLERANCE_METERS;
  }


  // 2. SHAFT LIMITS & REQUEST VALIDATION

  /**
   * Checks upper/lower shaft limit switches.
   * On violation, immediately cuts motor power, logs an error, and switches to EMERGENCY_STOP.
   */
  private boolean checkShaftLimits(int dir) {
    double currentAlt = elevator.altitude.getPosition();
    double minAlt = minFloor * Elevator.heightBetweenFloorsMeters;
    double maxAlt = maxFloor * Elevator.heightBetweenFloorsMeters;

    // Lower limit switch
    if (dir == -1 && (currentAlt - minAlt) <= 0.0) {
      triggerLimitViolation(
          String.format(
              "Lower shaft limit exceeded! altitude=%.2fm < min=%.2fm (floor %d)",
              currentAlt, minAlt, minFloor));
      return false;
    }

    // Upper limit switch
    if (dir == 1 && (currentAlt - maxAlt) >= 0.0) {
      triggerLimitViolation(
          String.format(
              "Upper shaft limit exceeded! altitude=%.2fm > max=%.2fm (floor %d)",
              currentAlt, maxAlt, maxFloor));
      return false;
    }

    return true;
  }

  private void triggerLimitViolation(String errorMessage) {
    cutMotorPower(errorMessage);
    this.lastError = errorMessage;
    elevator.direction = Elevator.Direction.IDLE;
    elevator.setOperatingState(Elevator.OperatingState.EMERGENCY_STOP);
    System.err.println("[SAFETY ERROR - " + elevator.elevatorID + "] " + errorMessage);
  }

  public boolean isFloorWithinLimits(int floor) {
    return floor >= minFloor && floor <= maxFloor;
  }

  /**
   * Check for every new REST request before entering the Path.
   */
  public boolean canAcceptRequest(Elevator.ElevatorRequest request) {

    if (request == null) return  false;

    if (fireAlarmLocked || elevator.operatingState != Elevator.OperatingState.NORMAL) {
      System.err.println(
          "[SAFETY - "
              + elevator.elevatorID
              + "] Request rejected: elevator in state "
              + elevator.operatingState);
      return false;
    }

    if (!isFloorWithinLimits(request.sourceFloor())
        || !isFloorWithinLimits(request.destinationFloor())) {
      System.err.println(
          "[SAFETY - "
              + elevator.elevatorID
              + "] Request rejected out of bounds ["
              + minFloor
              + ", "
              + maxFloor
              + "]: "
              + request);
      return false;
    }

    return true;
  }

  // 3. EMERGENCY PROTOCOLS (EN 81-73, EMERGENCY STOP, NO POWER)

  /**
   * Fire Protocol (EN 81-73).
   * Called repeatedly by Elevator's fireAlarm().
   */
  public void handleFireAlarm() {
    // If evacuation is already complete, stays locked with MotorStatus.OFF until reset
    if (fireAlarmLocked) {
      elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
      return;
    }
    int evacuationFloor = Math.max(minFloor, Math.min(maxFloor, EVACUATION_FLOOR));
    // First step as soon as FIRE_ALARM is triggered: clear all normal stops
    if (!fireAlarmInitialized) {
      peopleInside = elevator.peopleInside;
      fireAlarmInitialized = true;
      elevator.clearStops();
      System.err.println(
          "[FIRE ALARM - "
              + elevator.elevatorID
              + "] Activating evacuation to floor "
              + evacuationFloor + " with " + peopleInside + " people inside");
    }

    double evacuationAlt = evacuationFloor * Elevator.heightBetweenFloorsMeters;
    double currentAlt = elevator.altitude.getPosition();

    // Case A: Reached (or already at) evacuation floor
    if (Math.abs(currentAlt - evacuationAlt) <= ALIGNMENT_TOLERANCE_METERS) {
      elevator.altitude.setPosition(evacuationAlt);
      elevator.floor = evacuationFloor;
      elevator.direction = Elevator.Direction.IDLE;

      if (elevator.door.getDoorStatus() != Door.DoorStatus.OPEN) {
        assertSafeToOpenDoors();
        elevator.motor.openDoor();
      }

      elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
      fireAlarmLocked = true;
      System.err.println(
          "[FIRE ALARM - "
              + elevator.elevatorID
              + "] Evacuation completed at floor "
              + evacuationFloor
              + ". Doors OPEN, motor OFF. Waiting for reset.");
      return;
    }

    // Case B: Not at evacuation floor -> close doors if open
    if (elevator.door.getDoorStatus() != Door.DoorStatus.CLOSE) {
      elevator.motor.closeDoor();
      return;
    }

    // Direct transition to evacuation floor without stops
    int dir = (currentAlt > evacuationAlt) ? -1 : 1;
    elevator.setEvacuationTarget(EVACUATION_FLOOR, dir == 1 ? Elevator.Direction.UP : Elevator.Direction.DOWN);
    elevator.moveTowards(dir);
  }

  /**
   * Emergency Stop Protocol.
   * Immediate MotorStatus.OFF, hold position (mechanical brake), notify display.
   * Does not open doors if between floors.
   */
  public void handleEmergencyStop() {
    elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
    elevator.direction = Elevator.Direction.IDLE;

    if (!emergencyNotified) {
      emergencyNotified = true;
      String alignmentMsg =
          isAlignedWithFloor()
              ? "Aligned at floor " + elevator.floor + "."
              : "Between floors — doors remain locked.";
      System.err.println(
          "[EMERGENCY STOP - "
              + elevator.elevatorID
              + "] Motor OFF, mechanical brake active. "
              + alignmentMsg);
    }
  }

  /**
   * Power Outage Protocol (NO_POWER).
   * Immediate MotorStatus.OFF, hold position (mechanical brake), notify display.
   * Does not open doors if between floors.
   */
  public void handleNoPower() {
    elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
    elevator.direction = Elevator.Direction.IDLE;

    if (!noPowerNotified) {
      noPowerNotified = true;
      String alignmentMsg =
          isAlignedWithFloor()
              ? "Aligned at floor " + elevator.floor + "."
              : "Between floors — doors remain locked.";
      System.err.println(
          "[NO POWER - "
              + elevator.elevatorID
              + "] Power outage! Motor OFF, mechanical brake active. "
              + alignmentMsg);
    }
  }

  /**
   * Resets the elevator to normal operation (after FIRE_ALARM / EMERGENCY_STOP / NO_POWER).
   */
  public void reset() {
    elevator.setOperatingState(Elevator.OperatingState.NORMAL);
    fireAlarmInitialized = false;
    if (elevator.door.getDoorStatus() == Door.DoorStatus.OPEN) {
      elevator.motor.closeDoor();
    }
    if(fireAlarmLocked) {
      elevator.clearStops();
    }
    peopleInside = 0;
    fireAlarmLocked = false;
    emergencyNotified = false;
    noPowerNotified = false;
    lastError = null;
    elevator.motor.setMotorStatus(Motor.MotorStatus.ON);
    System.out.println("[SAFETY - " + elevator.elevatorID + "] Reset complete. State: NORMAL.");
  }

  private void cutMotorPower(String reason) {
    elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
    System.err.println("[SAFETY CHAIN - " + elevator.elevatorID + "] " + reason);
  }

  public String getLastError() {
    return lastError;
  }

  public boolean isFireAlarmLocked() {
    return fireAlarmLocked;
  }

  public int getMinFloor() {
    return minFloor;
  }

  public int getMaxFloor() {
    return maxFloor;
  }
}
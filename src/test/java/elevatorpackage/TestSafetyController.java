package elevatorpackage;

import java.lang.reflect.Field;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import elevatorpackage.Elevator.Direction;
import elevatorpackage.Elevator.OperatingState;
import elevatorpackage.elevatorelements.Door.DoorStatus;
import elevatorpackage.elevatorelements.Motor.MotorStatus;

public class TestSafetyController {
  private static final double STANDARD_WIDTH = 1.7;
  private static final double STANDARD_LENGTH = 2.0;
  private static final double STANDARD_HEIGHT = 2.4;
  private static final double STANDARD_SPEED = 2.0;
  private static final int MIN_FLOOR = 0;
  private static final int MAX_FLOOR = 10;

  private Elevator elevator;
  private SafetyController safety;

  @Before
  public void setup() throws Exception {
    // Speed up virtual time and create an isolated elevator (no server/background thread races)
    Elevator.oneSecond = 50;
    elevator =
        new Elevator(
            STANDARD_WIDTH, STANDARD_LENGTH, STANDARD_HEIGHT, STANDARD_SPEED, "A", 2);
    safety = new SafetyController(elevator, MIN_FLOOR, MAX_FLOOR);
    attachSafetyToElevator(elevator, safety);
  }

  @After
  public void tearDown() {
    Elevator.oneSecond = 1000;
  }

  // Helper to wire the SafetyController into Elevator's private field without calling elevatorStart()
  private void attachSafetyToElevator(Elevator targetElevator, SafetyController controller)
      throws Exception {
    Field safetyField = Elevator.class.getDeclaredField("safety");
    safetyField.setAccessible(true);
    safetyField.set(targetElevator, controller);
  }

  // =========================================================================
  // 1. CONSTRUCTOR & INITIAL STATE
  // =========================================================================

  @Test
  public void testConstructorAndInitialState() {
    Assert.assertEquals("failure - wrong minFloor", MIN_FLOOR, safety.getMinFloor());
    Assert.assertEquals("failure - wrong maxFloor", MAX_FLOOR, safety.getMaxFloor());
    Assert.assertFalse("failure - fire alarm should not start locked", safety.isFireAlarmLocked());
    Assert.assertNull("failure - lastError should start null", safety.getLastError());
  }

  @Test
  public void testConstructorAllowsEqualMinAndMaxFloor() {
    SafetyController singleFloorSafety = new SafetyController(elevator, 0, 0);
    Assert.assertEquals("failure - wrong minFloor", 0, singleFloorSafety.getMinFloor());
    Assert.assertEquals("failure - wrong maxFloor", 0, singleFloorSafety.getMaxFloor());
  }

  @Test
  public void testConstructorAllowsNegativeBasementFloors() {
    SafetyController basementSafety = new SafetyController(elevator, -3, 5);
    Assert.assertEquals("failure - wrong basement minFloor", -3, basementSafety.getMinFloor());
    Assert.assertTrue("failure - basement floor -2 should be within limits",
        basementSafety.isFloorWithinLimits(-2));
    Assert.assertFalse("failure - floor -4 should be out of limits",
        basementSafety.isFloorWithinLimits(-4));
  }

  @Test(expected = IllegalArgumentException.class)
  public void testConstructorMinGreaterThanMaxThrowsException() {
    new SafetyController(elevator, 10, 5);
  }

  // =========================================================================
  // 2. SAFETY CHAIN (assertSafeToMove)
  // =========================================================================

  @Test
  public void testAssertSafeToMoveNormalWithClosedDoor() {
    // Position the cabin at floor 5 (middle of the shaft)
    elevator.floor = 5;
    elevator.altitude.setPosition(5 * Elevator.heightBetweenFloorsMeters);
    elevator.door.setDoorStatus(DoorStatus.CLOSE);
    elevator.motor.setMotorStatus(MotorStatus.OFF);

    Assert.assertTrue(
        "failure - elevator should be allowed to move UP in NORMAL state",
        safety.assertSafeToMove(1));
    Assert.assertEquals(
        "failure - motor should be ON when safe to move",
        MotorStatus.ON,
        elevator.motor.getMotorStatus());

    Assert.assertTrue(
        "failure - elevator should be allowed to move DOWN in NORMAL state",
        safety.assertSafeToMove(-1));
    Assert.assertEquals(
        "failure - motor should remain ON when safe to move",
        MotorStatus.ON,
        elevator.motor.getMotorStatus());
  }

  @Test
  public void testAssertSafeToMoveBlockedInEmergencyNoPowerAndOverloaded() {
    elevator.floor = 5;
    elevator.altitude.setPosition(5 * Elevator.heightBetweenFloorsMeters);

    OperatingState[] blockedStates = {
      OperatingState.EMERGENCY_STOP, OperatingState.NO_POWER, OperatingState.OVERLOADED
    };

    for (OperatingState state : blockedStates) {
      elevator.motor.setMotorStatus(MotorStatus.ON);
      elevator.setOperatingState(state);

      Assert.assertFalse(
          "failure - movement should be blocked in state " + state, safety.assertSafeToMove(1));
      Assert.assertEquals(
          "failure - motor power should be cut in state " + state,
          MotorStatus.OFF,
          elevator.motor.getMotorStatus());
    }
  }

  @Test
  public void testAssertSafeToMoveBlockedWhenDoorNotClosed() {
    elevator.floor = 5;
    elevator.altitude.setPosition(5 * Elevator.heightBetweenFloorsMeters);

    DoorStatus[] unsafeDoorStates = {DoorStatus.OPEN, DoorStatus.OPENING, DoorStatus.CLOSING};

    for (DoorStatus doorStatus : unsafeDoorStates) {
      elevator.motor.setMotorStatus(MotorStatus.ON);
      elevator.door.setDoorStatus(doorStatus);

      Assert.assertFalse(
          "failure - movement must be blocked when door is " + doorStatus,
          safety.assertSafeToMove(1));
      Assert.assertEquals(
          "failure - motor must be OFF when door is " + doorStatus,
          MotorStatus.OFF,
          elevator.motor.getMotorStatus());
    }
  }

  @Test
  public void testAssertSafeToMoveAllowedInFireAlarmBeforeLock() {
    elevator.floor = 3;
    elevator.altitude.setPosition(3 * Elevator.heightBetweenFloorsMeters);
    elevator.setOperatingState(OperatingState.FIRE_ALARM);
    elevator.door.setDoorStatus(DoorStatus.CLOSE);

    Assert.assertTrue(
        "failure - elevator should be allowed to evacuate during FIRE_ALARM before locking",
        safety.assertSafeToMove(-1));
    Assert.assertEquals(
        "failure - motor should be ON during evacuation",
        MotorStatus.ON,
        elevator.motor.getMotorStatus());
  }

  @Test
  public void testAssertSafeToMoveBlockedWhenFireAlarmLocked() {
    // Complete fire alarm evacuation at floor 0 so fireAlarmLocked becomes true
    elevator.setOperatingState(OperatingState.FIRE_ALARM);
    safety.handleFireAlarm();
    Assert.assertTrue("failure - fire alarm should be locked", safety.isFireAlarmLocked());

    // Even if doors are manually closed, locked fire alarm must keep motor OFF
    elevator.door.setDoorStatus(DoorStatus.CLOSE);
    elevator.motor.setMotorStatus(MotorStatus.ON);

    Assert.assertFalse(
        "failure - movement must be blocked when fire alarm is locked",
        safety.assertSafeToMove(1));
    Assert.assertEquals(
        "failure - motor must be OFF when fire alarm is locked",
        MotorStatus.OFF,
        elevator.motor.getMotorStatus());
  }

  @Test
  public void testShaftLimitViolationBelowMinTriggersEmergencyStop() {
    elevator.altitude.setPosition(MIN_FLOOR * Elevator.heightBetweenFloorsMeters - 0.1);
    elevator.direction = Direction.DOWN;

    Assert.assertFalse(
        "failure - moving down below minFloor must be blocked", safety.assertSafeToMove(-1));
    Assert.assertEquals(
        "failure - motor should be OFF after lower shaft violation",
        MotorStatus.OFF,
        elevator.motor.getMotorStatus());
    Assert.assertEquals(
        "failure - state should become EMERGENCY_STOP after violation",
        OperatingState.EMERGENCY_STOP,
        elevator.operatingState);
    Assert.assertEquals(
        "failure - direction should be IDLE after violation", Direction.IDLE, elevator.direction);
    Assert.assertNotNull(
        "failure - lastError should record the violation message", safety.getLastError());
  }

  @Test
  public void testShaftLimitViolationAboveMaxTriggersEmergencyStop() {
    elevator.altitude.setPosition(MAX_FLOOR * Elevator.heightBetweenFloorsMeters + 0.1);
    elevator.direction = Direction.UP;

    Assert.assertFalse(
        "failure - moving up above maxFloor must be blocked", safety.assertSafeToMove(1));
    Assert.assertEquals(
        "failure - motor should be OFF after upper shaft violation",
        MotorStatus.OFF,
        elevator.motor.getMotorStatus());
    Assert.assertEquals(
        "failure - state should become EMERGENCY_STOP after violation",
        OperatingState.EMERGENCY_STOP,
        elevator.operatingState);
    Assert.assertEquals(
        "failure - direction should be IDLE after violation", Direction.IDLE, elevator.direction);
    Assert.assertNotNull(
        "failure - lastError should record the violation message", safety.getLastError());
  }

  // [BUG-EXPOSING TEST] Currently FAILS: checkShaftLimits uses '< 0.0' instead of '<= 0.0',
  // allowing the cabin to move below minFloor when already positioned at minFloor.
  @Test
  public void testAssertSafeToMoveAtExactMinFloorMovingDownIsBlocked() {
    elevator.floor = MIN_FLOOR;
    elevator.altitude.setPosition(MIN_FLOOR * Elevator.heightBetweenFloorsMeters);

    Assert.assertFalse(
        "failure - cabin at exact minFloor must NOT be allowed to move further down",
        safety.assertSafeToMove(-1));
    Assert.assertEquals(
        "failure - motor must be OFF when attempting to go below minFloor",
        MotorStatus.OFF,
        elevator.motor.getMotorStatus());
  }

  // [BUG-EXPOSING TEST] Currently FAILS: checkShaftLimits uses '> 0.0' instead of '>= 0.0',
  // allowing the cabin to move above maxFloor when already positioned at maxFloor.
  @Test
  public void testAssertSafeToMoveAtExactMaxFloorMovingUpIsBlocked() {
    elevator.floor = MAX_FLOOR;
    elevator.altitude.setPosition(MAX_FLOOR * Elevator.heightBetweenFloorsMeters);

    Assert.assertFalse(
        "failure - cabin at exact maxFloor must NOT be allowed to move further up",
        safety.assertSafeToMove(1));
    Assert.assertEquals(
        "failure - motor must be OFF when attempting to go above maxFloor",
        MotorStatus.OFF,
        elevator.motor.getMotorStatus());
  }

  // [BUG-EXPOSING TEST] Currently FAILS: assertSafeToMove uses a blacklist instead of a whitelist,
  // so a null operatingState slips through and turns the motor ON.
  @Test
  public void testAssertSafeToMoveBlockedWhenOperatingStateIsNull() {
    elevator.floor = 5;
    elevator.altitude.setPosition(5 * Elevator.heightBetweenFloorsMeters);
    elevator.setOperatingState(null);

    Assert.assertFalse(
        "failure - fail-safe chain must block movement if operatingState is null",
        safety.assertSafeToMove(1));
    Assert.assertEquals(
        "failure - motor must be OFF if operatingState is null",
        MotorStatus.OFF,
        elevator.motor.getMotorStatus());
  }

  // =========================================================================
  // 3. ALIGNMENT & DOOR OPENING SAFETY
  // =========================================================================

  @Test
  public void testIsAlignedWithFloorWithinAndOutsideTolerance() {
    elevator.floor = 2;
    double floorAlt = 2 * Elevator.heightBetweenFloorsMeters; // 6.0m

    elevator.altitude.setPosition(floorAlt);
    Assert.assertTrue("failure - exact floor altitude should be aligned",
        safety.isAlignedWithFloor());

    elevator.altitude.setPosition(floorAlt + 0.049);
    Assert.assertTrue("failure - altitude within +0.05m tolerance should be aligned",
        safety.isAlignedWithFloor());

    elevator.altitude.setPosition(floorAlt - 0.049);
    Assert.assertTrue("failure - altitude within -0.05m tolerance should be aligned",
        safety.isAlignedWithFloor());

    elevator.altitude.setPosition(floorAlt + 0.06);
    Assert.assertFalse("failure - altitude beyond +0.05m tolerance should NOT be aligned",
        safety.isAlignedWithFloor());

    elevator.altitude.setPosition(floorAlt - 0.06);
    Assert.assertFalse("failure - altitude beyond -0.05m tolerance should NOT be aligned",
        safety.isAlignedWithFloor());
  }

  @Test
  public void testAssertSafeToOpenDoorsWhenIdleAndAligned() {
    elevator.floor = 2;
    elevator.altitude.setPosition(2 * Elevator.heightBetweenFloorsMeters);
    elevator.direction = Direction.IDLE;

    // Should complete without throwing any exception
    safety.assertSafeToOpenDoors();
  }

  @Test(expected = IllegalStateException.class)
  public void testAssertSafeToOpenDoorsWhileMovingUpThrows() {
    elevator.floor = 2;
    elevator.altitude.setPosition(2 * Elevator.heightBetweenFloorsMeters);
    elevator.direction = Direction.UP;

    safety.assertSafeToOpenDoors();
  }

  @Test(expected = IllegalStateException.class)
  public void testAssertSafeToOpenDoorsWhileMovingDownThrows() {
    elevator.floor = 2;
    elevator.altitude.setPosition(2 * Elevator.heightBetweenFloorsMeters);
    elevator.direction = Direction.DOWN;

    safety.assertSafeToOpenDoors();
  }

  @Test(expected = IllegalStateException.class)
  public void testAssertSafeToOpenDoorsWhenMisalignedThrows() {
    elevator.floor = 1;
    elevator.altitude.setPosition(1 * Elevator.heightBetweenFloorsMeters + 1.5);
    elevator.direction = Direction.IDLE;

    safety.assertSafeToOpenDoors();
  }

  // =========================================================================
  // 4. FLOOR LIMITS & REQUEST VALIDATION
  // =========================================================================

  @Test
  public void testIsFloorWithinLimits() {
    Assert.assertTrue("failure - minFloor should be valid", safety.isFloorWithinLimits(MIN_FLOOR));
    Assert.assertTrue("failure - maxFloor should be valid", safety.isFloorWithinLimits(MAX_FLOOR));
    Assert.assertTrue("failure - middle floor should be valid", safety.isFloorWithinLimits(5));
    Assert.assertFalse("failure - below minFloor should be invalid",
        safety.isFloorWithinLimits(MIN_FLOOR - 1));
    Assert.assertFalse("failure - above maxFloor should be invalid",
        safety.isFloorWithinLimits(MAX_FLOOR + 1));
  }

  @Test
  public void testCanAcceptRequestValidAndOutOfBounds() {
    Assert.assertTrue(
        "failure - valid request within bounds should be accepted",
        safety.canAcceptRequest(new Elevator.ElevatorRequest(0, 10)));
    Assert.assertFalse(
        "failure - request with source below minFloor should be rejected",
        safety.canAcceptRequest(new Elevator.ElevatorRequest(-1, 5)));
    Assert.assertFalse(
        "failure - request with source above maxFloor should be rejected",
        safety.canAcceptRequest(new Elevator.ElevatorRequest(11, 5)));
    Assert.assertFalse(
        "failure - request with destination below minFloor should be rejected",
        safety.canAcceptRequest(new Elevator.ElevatorRequest(2, -1)));
    Assert.assertFalse(
        "failure - request with destination above maxFloor should be rejected",
        safety.canAcceptRequest(new Elevator.ElevatorRequest(2, 12)));
  }

  @Test
  public void testCanAcceptRequestRejectedWhenNotNormal() {
    Elevator.ElevatorRequest validReq = new Elevator.ElevatorRequest(1, 4);
    OperatingState[] nonNormalStates = {
      OperatingState.EMERGENCY_STOP,
      OperatingState.FIRE_ALARM,
      OperatingState.NO_POWER,
      OperatingState.OVERLOADED
    };

    for (OperatingState state : nonNormalStates) {
      elevator.setOperatingState(state);
      Assert.assertFalse(
          "failure - request must be rejected in state " + state,
          safety.canAcceptRequest(validReq));
    }
  }

  // [BUG-EXPOSING TEST] Currently FAILS with NullPointerException:
  // canAcceptRequest dereferences request.sourceFloor() without checking for null.
  @Test
  public void testCanAcceptRequestWithNullReturnsFalse() {
    Assert.assertFalse(
        "failure - null request should be safely rejected instead of throwing NPE",
        safety.canAcceptRequest(null));
  }

  // =========================================================================
  // 5. EMERGENCY PROTOCOLS (FIRE_ALARM, EMERGENCY_STOP, NO_POWER, RESET)
  // =========================================================================

  @Test
  public void testHandleFireAlarmAtEvacuationFloorOpensDoorsAndLocks() {
    elevator.floor = 0;
    elevator.altitude.setPosition(0.0);
    elevator.door.setDoorStatus(DoorStatus.CLOSE);
    elevator.setOperatingState(OperatingState.FIRE_ALARM);

    safety.handleFireAlarm();

    Assert.assertTrue("failure - fire alarm should lock once at evacuation floor",
        safety.isFireAlarmLocked());
    Assert.assertEquals("failure - doors must open at evacuation floor",
        DoorStatus.OPEN, elevator.door.getDoorStatus());
    Assert.assertEquals("failure - motor must be OFF after evacuation",
        MotorStatus.OFF, elevator.motor.getMotorStatus());
    Assert.assertEquals("failure - direction must be IDLE after evacuation",
        Direction.IDLE, elevator.direction);

    // Calling handleFireAlarm again while locked must keep motor OFF
    elevator.motor.setMotorStatus(MotorStatus.ON);
    safety.handleFireAlarm();
    Assert.assertEquals("failure - locked fire alarm must force motor OFF",
        MotorStatus.OFF, elevator.motor.getMotorStatus());
  }

  @Test
  public void testHandleFireAlarmEvacuatesFromUpperFloor() {
    // Start at floor 2 with doors open and an active normal request
    elevator.addRequest(new Elevator.ElevatorRequest(5, 8));
    elevator.floor = 2;
    elevator.altitude.setPosition(2 * Elevator.heightBetweenFloorsMeters);
    elevator.door.setDoorStatus(DoorStatus.OPEN);
    elevator.setOperatingState(OperatingState.FIRE_ALARM);

    // First tick must close the open doors and start moving down
    safety.handleFireAlarm();
    try {
        Thread.sleep(2005);
    } catch (InterruptedException e) {
        System.out.println(e);
    }
    Assert.assertEquals("failure - doors must close before evacuation movement",
        DoorStatus.CLOSE, elevator.door.getDoorStatus());
    safety.handleFireAlarm();
    Assert.assertEquals("failure - elevator should head DOWN to floor 0",
        Direction.DOWN, elevator.direction);
    Assert.assertFalse("failure - fire alarm should not be locked mid-evacuation",
        safety.isFireAlarmLocked());

    // Simulate remaining ticks until evacuation finishes
    int maxSteps = 500;
    for (int i = 0; i < maxSteps && !safety.isFireAlarmLocked(); i++) {
      safety.handleFireAlarm();
    }

    Assert.assertTrue("failure - elevator should finish evacuation and lock",
        safety.isFireAlarmLocked());
    Assert.assertEquals("failure - elevator must evacuate to floor 0", 0, elevator.floor);
    Assert.assertEquals("failure - altitude must be 0.0m at evacuation floor",
        0.0, elevator.altitude.getPosition(), 0.001);
    Assert.assertEquals("failure - doors must be OPEN after evacuation",
        DoorStatus.OPEN, elevator.door.getDoorStatus());
    Assert.assertEquals("failure - motor must be OFF after evacuation",
        MotorStatus.OFF, elevator.motor.getMotorStatus());
  }

  // [BUG-EXPOSING TEST] Currently FAILS: EVACUATION_FLOOR is hardcoded to 0.
  // For a shaft serving floors [2, 10], fire alarm drives the cabin below minFloor
  // and triggers a shaft limit violation (EMERGENCY_STOP) instead of evacuating safely.
  @Test
  public void testHandleFireAlarmInShaftWithMinFloorAboveZero() throws Exception {
    Elevator highShaftElevator =
        new Elevator(STANDARD_WIDTH, STANDARD_LENGTH, STANDARD_HEIGHT, STANDARD_SPEED, "B", 2);
    SafetyController highShaftSafety = new SafetyController(highShaftElevator, 2, 10);
    attachSafetyToElevator(highShaftElevator, highShaftSafety);

    highShaftElevator.floor = 3;
    highShaftElevator.altitude.setPosition(3 * Elevator.heightBetweenFloorsMeters);
    highShaftElevator.setOperatingState(OperatingState.FIRE_ALARM);

    int maxSteps = 500;
    for (int i = 0;
        i < maxSteps
            && !highShaftSafety.isFireAlarmLocked()
            && highShaftElevator.operatingState == OperatingState.FIRE_ALARM;
        i++) {
      highShaftSafety.handleFireAlarm();
    }

    Assert.assertNotEquals(
        "failure - fire alarm should NOT trigger EMERGENCY_STOP shaft violation",
        OperatingState.EMERGENCY_STOP,
        highShaftElevator.operatingState);
    Assert.assertTrue(
        "failure - fire alarm should complete evacuation within valid shaft bounds",
        highShaftSafety.isFireAlarmLocked());
  }

  @Test
  public void testHandleEmergencyStopHoldsPositionAndLocksDoorsBetweenFloors() {
    double midFloorAltitude = 4.5; // Between floor 1 (3m) and floor 2 (6m)
    elevator.floor = 1;
    elevator.altitude.setPosition(midFloorAltitude);
    elevator.direction = Direction.UP;
    elevator.door.setDoorStatus(DoorStatus.CLOSE);
    elevator.motor.setMotorStatus(MotorStatus.ON);
    elevator.setOperatingState(OperatingState.EMERGENCY_STOP);

    safety.handleEmergencyStop();

    Assert.assertEquals("failure - motor must be OFF on EMERGENCY_STOP",
        MotorStatus.OFF, elevator.motor.getMotorStatus());
    Assert.assertEquals("failure - direction must be IDLE on EMERGENCY_STOP",
        Direction.IDLE, elevator.direction);
    Assert.assertEquals("failure - doors must remain CLOSE between floors",
        DoorStatus.CLOSE, elevator.door.getDoorStatus());
    Assert.assertEquals("failure - cabin must hold its altitude",
        midFloorAltitude, elevator.altitude.getPosition(), 0.001);
  }

  @Test
  public void testHandleNoPowerHoldsPositionAndLocksDoorsBetweenFloors() {
    double midFloorAltitude = 7.5; // Between floor 2 (6m) and floor 3 (9m)
    elevator.floor = 2;
    elevator.altitude.setPosition(midFloorAltitude);
    elevator.direction = Direction.DOWN;
    elevator.door.setDoorStatus(DoorStatus.CLOSE);
    elevator.motor.setMotorStatus(MotorStatus.ON);
    elevator.setOperatingState(OperatingState.NO_POWER);

    safety.handleNoPower();

    Assert.assertEquals("failure - motor must be OFF on NO_POWER",
        MotorStatus.OFF, elevator.motor.getMotorStatus());
    Assert.assertEquals("failure - direction must be IDLE on NO_POWER",
        Direction.IDLE, elevator.direction);
    Assert.assertEquals("failure - doors must remain CLOSE between floors",
        DoorStatus.CLOSE, elevator.door.getDoorStatus());
    Assert.assertEquals("failure - cabin must hold its altitude",
        midFloorAltitude, elevator.altitude.getPosition(), 0.001);
  }

  // [BUG-EXPOSING TEST] Currently FAILS: reset() restores NORMAL and MotorStatus.ON
  // without closing the doors left OPEN by handleFireAlarm(), causing an infinite
  // livelock as soon as the elevator tries to move again.
  @Test
  public void testResetAfterFireAlarmRestoresNormalOperationAndClosesDoors() {
    elevator.setOperatingState(OperatingState.FIRE_ALARM);
    safety.handleFireAlarm();
    Assert.assertTrue("failure - precondition: fire alarm should be locked",
        safety.isFireAlarmLocked());
    Assert.assertEquals("failure - precondition: doors should be OPEN",
        DoorStatus.OPEN, elevator.door.getDoorStatus());

    safety.reset();

    Assert.assertFalse("failure - fire alarm lock should be cleared after reset",
        safety.isFireAlarmLocked());
    Assert.assertNull("failure - lastError should be cleared after reset", safety.getLastError());
    Assert.assertEquals("failure - operating state should return to NORMAL",
        OperatingState.NORMAL, elevator.operatingState);
    Assert.assertEquals("failure - motor should be ON after reset",
        MotorStatus.ON, elevator.motor.getMotorStatus());
    Assert.assertEquals("failure - doors must be closed after reset to avoid livelock",
        DoorStatus.CLOSE, elevator.door.getDoorStatus());
    Assert.assertTrue("failure - elevator must be able to move again after reset",
        safety.assertSafeToMove(1));
  }
}
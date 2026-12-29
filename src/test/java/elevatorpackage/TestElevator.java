package elevatorpackage;

import elevatorpackage.Elevator.ElevatorRequest;
import elevatorpackage.Elevator.OperatingState;
import elevatorpackage.elevatorelements.Door.DoorStatus;
import elevatorpackage.elevatorelements.Motor.MotorStatus;
import java.util.function.BooleanSupplier;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

/**
 * These tests expect that no central server is running, so the elevator uses the default floor
 * limits 0..20.
 */
public class TestElevator {
  private static final long TIMEOUT_MS = 10_000;

  private Elevator elevator;

  @Before
  public void setup() {
    Elevator.oneSecond = 100; // 10x faster than real time; set before the Motor is created
    Elevator.fps = 25;
    elevator = newElevator();
    elevator.elevatorStart();
  }

  @After
  public void teardown() {
    elevator.stop();
    Elevator.oneSecond = 1000;
  }

  private static Elevator newElevator() {
    return new Elevator(1.7, 2.0, 2.4, 2.0, "A", 2);
  }

  /** Polls instead of sleeping a fixed time, so a slow machine doesn't fail the test. */
  private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
    long deadline = System.currentTimeMillis() + TIMEOUT_MS;
    while (!condition.getAsBoolean()) {
      if (System.currentTimeMillis() > deadline) {
        Assert.fail("Timed out waiting for: " + what);
      }
      Thread.sleep(2);
    }
  }

  private boolean doorIs(DoorStatus status) {
    return elevator.door.getDoorStatus() == status;
  }

  private void waitForDoorOpenAt(int floor) throws InterruptedException {
    waitFor("door open at floor " + floor, () -> elevator.floor == floor && doorIs(DoorStatus.OPEN));
    Assert.assertEquals(
        floor * Elevator.heightBetweenFloorsMeters, elevator.altitude.getPosition(), 0.01);
  }

  private void waitForEvacuation() throws InterruptedException {
    waitFor(
        "evacuation",
        () ->
            elevator.floor == 0
                && doorIs(DoorStatus.OPEN)
                && elevator.motor.getMotorStatus() == MotorStatus.OFF);
    Thread.sleep(50); // the lock flag is set right after the motor is turned off
  }

  @Test
  public void startsIdleAtGroundFloor() {
    Assert.assertEquals("A", elevator.elevatorID);
    Assert.assertEquals(0, elevator.floor);
    Assert.assertEquals(Elevator.Direction.IDLE, elevator.direction);
    Assert.assertEquals(OperatingState.NORMAL, elevator.operatingState);
    Assert.assertTrue(doorIs(DoorStatus.CLOSE));
  }

  @Test
  public void servesPickupBeforeDropoff() throws InterruptedException {
    Assert.assertTrue(elevator.addRequest(new ElevatorRequest(3, 1)));
    waitForDoorOpenAt(3);
    waitForDoorOpenAt(1);
    waitFor("door closed", () -> doorIs(DoorStatus.CLOSE));
  }

  @Test
  public void doorOpensThenCloses() throws InterruptedException {
    elevator.addRequest(new ElevatorRequest(0, 0));
    waitFor("open", () -> doorIs(DoorStatus.OPEN));
    waitFor("closing", () -> doorIs(DoorStatus.CLOSING));
    waitFor("closed", () -> doorIs(DoorStatus.CLOSE));
  }

  @Test
  public void rejectsFloorsOutsideLimits() {
    ElevatorRequest tooLow = new ElevatorRequest(-1, 3);
    ElevatorRequest tooHigh = new ElevatorRequest(0, 21);
    Assert.assertFalse(elevator.addRequest(tooLow));
    Assert.assertFalse(elevator.addRequest(tooHigh));
    Assert.assertEquals(Long.MAX_VALUE, elevator.checkRequestCost(tooHigh));
  }

  @Test
  public void rejectsRequestsBeforeStart() {
    Elevator notStarted = newElevator();
    ElevatorRequest request = new ElevatorRequest(1, 2);
    Assert.assertFalse(notStarted.addRequest(request));
    Assert.assertEquals(Long.MAX_VALUE, notStarted.checkRequestCost(request));
  }

  @Test
  public void costCheckDoesNotAddTheRequest() throws InterruptedException {
    Assert.assertTrue(elevator.checkRequestCost(new ElevatorRequest(3, 5)) < Long.MAX_VALUE);
    Thread.sleep(3 * Elevator.oneSecond);
    Assert.assertEquals(0.0, elevator.altitude.getPosition(), 0.001);
  }

  @Test
  public void emergencyStopHaltsAndResetRestoresService() throws InterruptedException {
    elevator.addRequest(new ElevatorRequest(10, 0));
    waitFor("moving", () -> elevator.floor >= 2);

    elevator.setOperatingState(OperatingState.EMERGENCY_STOP);
    Thread.sleep(Elevator.oneSecond); // let any step already in progress finish
    double stoppedAt = elevator.altitude.getPosition();
    Thread.sleep(2 * Elevator.oneSecond);

    Assert.assertEquals(stoppedAt, elevator.altitude.getPosition(), 0.001);
    Assert.assertFalse(elevator.addRequest(new ElevatorRequest(1, 2)));

    elevator.resetSafety();
    Assert.assertTrue(elevator.addRequest(new ElevatorRequest(1, 1)));
    waitForDoorOpenAt(1);
  }

  @Test
  public void fireAlarmReturnsToGroundFloorAndRejectsRequests() throws InterruptedException {
    elevator.addRequest(new ElevatorRequest(3, 5));
    waitForDoorOpenAt(3);
    waitFor("door closed", () -> doorIs(DoorStatus.CLOSE));

    elevator.setOperatingState(OperatingState.FIRE_ALARM);
    waitForEvacuation();

    Assert.assertEquals(0.0, elevator.altitude.getPosition(), 0.05);
    Assert.assertFalse(elevator.addRequest(new ElevatorRequest(1, 2)));
  }

  @Test
  public void fireAlarmWhileDoorIsOpenEvacuatesAfterItCloses() throws InterruptedException {
    elevator.addRequest(new ElevatorRequest(3, 3));
    waitForDoorOpenAt(3);

    // Raised while the door is open: the door cycle finishes before the car starts down
    elevator.setOperatingState(OperatingState.FIRE_ALARM);
    waitFor("door closed", () -> doorIs(DoorStatus.CLOSE));

    Assert.assertTrue(
        "car jumped after closing the door",
        elevator.altitude.getPosition() > 2 * Elevator.heightBetweenFloorsMeters);
    waitForEvacuation();
  }

  @Test
  public void worksAgainAfterFireAlarmReset() throws InterruptedException {
    elevator.setOperatingState(OperatingState.FIRE_ALARM);
    waitForEvacuation();

    elevator.resetSafety();

    Assert.assertTrue(doorIs(DoorStatus.CLOSE));
    Assert.assertEquals(OperatingState.NORMAL, elevator.operatingState);
    Assert.assertTrue(elevator.addRequest(new ElevatorRequest(2, 2)));
    waitForDoorOpenAt(2);
  }

  @Test
  public void stopEndsTheRunLoop() {
    elevator.stop();
    Assert.assertFalse(elevator.running);
  }
}

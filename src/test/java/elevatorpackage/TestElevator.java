package elevatorpackage;

import elevatorpackage.Elevator.ElevatorRequest;
import elevatorpackage.elevatorelements.Door.DoorStatus;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestElevator {
  private final double SandardHeight = 2.4;
  private final double StandardWidth = 1.7;
  private final double StandardLength = 2;
  private final double StandardSpeed = 2.0;
  private Elevator dElevator;

  @Before
  public void setup() {
    // Reset static index so IDs always start from 'A', and speed up time for faster tests
    Elevator.oneSecond = 50;
    dElevator = new Elevator(StandardWidth, StandardLength, SandardHeight, StandardSpeed, "A", 2, 0, 20);
    dElevator.elevatorStart();
  }

  @After
  public void setdown() {
    // Stop the elevator thread and free the port after each test
    Elevator.oneSecond = 1000;
    dElevator.stop();
  }

  @Test
  public void testConstructorAndStartingState() {
    // Check initial values and make sure sequential IDs ('A', 'B', 'C') are assigned properly
    Assert.assertTrue("failure:starting floor is not 0", dElevator.floor == 0);
    Assert.assertTrue(
        "failure:starting direction not right", dElevator.direction == Elevator.Direction.IDLE);
    Assert.assertTrue(
        "failure:starting operating state not right",
        dElevator.operatingState == Elevator.OperatingState.NORMAL);

    Elevator d2Elevator =
        new Elevator(StandardWidth, StandardLength, SandardHeight, StandardSpeed, "B", 2, 0, 20);
    Elevator d3Elevator =
        new Elevator(StandardWidth, StandardLength, SandardHeight, StandardSpeed, "C", 2, 0, 20);
    d2Elevator.elevatorStart();
    d3Elevator.elevatorStart();

    Assert.assertTrue("failure:not right ID", dElevator.elevatorID.equals("A"));
    Assert.assertTrue("failure:not right ID", d2Elevator.elevatorID.equals("B"));
    Assert.assertTrue("failure:not right ID", d3Elevator.elevatorID.equals("C"));
    Assert.assertTrue(
        "failure:starting door not close", dElevator.door.getDoorStatus() == DoorStatus.CLOSE);

    // Clean up the extra elevators
    d2Elevator.stop();
    d3Elevator.stop();
  }

  @Test
  public void testMoveUpDown() {
    // Test manual movement step-by-step (up to floor 1 and back down to 0)
    int moves =
        (int) (Elevator.heightBetweenFloorsMeters / dElevator.motor.getSpeed() + 1) * Elevator.fps;
    for (int i = 0; i < moves; i++) {
      dElevator.moveTowards(1);
    }
    Assert.assertTrue("failure:moving up has a problem", dElevator.floor == 1);

    for (int i = 0; i < moves; i++) {
      dElevator.moveTowards(-1);
    }
    Assert.assertTrue("failure:moving down has a problem", dElevator.floor == 0);
  }

  @Test
  public void testReachDestination() throws InterruptedException {
    // Test full trip using the elevator's background thread
    dElevator.addRequest(new ElevatorRequest(3, 3));

    Thread.sleep(
        (int) (Elevator.heightBetweenFloorsMeters * 3 / dElevator.motor.getSpeed())
                * Elevator.oneSecond
            + 150);
    // For 3 floors (9m) at 2 m/s it takes 4.5 "virtual" seconds.
    // With oneSecond = 50ms, travel takes ~225ms + 300ms for doors = ~525ms.
    // We wait 700ms to be sure it arrived and closed the doors.

    Assert.assertEquals("failure: elevator did not reach floor 3", 3, dElevator.floor);
    Assert.assertEquals(
        "failure: direction should be IDLE", Elevator.Direction.IDLE, dElevator.direction);
    Assert.assertEquals(
        "failure: wrong altitude at destination",
        3 * Elevator.heightBetweenFloorsMeters,
        dElevator.altitude.getPosition(),
        0.01);
  }

  @Test
  public void testDoorCycle() throws InterruptedException {
    // Test door states (OPEN -> CLOSING -> CLOSE) at floor 0
    dElevator.addRequest(new ElevatorRequest(0, 0));
    Thread.sleep(3 * Elevator.oneSecond);
    Assert.assertTrue(
        "failure:problem with DoorOpening", dElevator.door.getDoorStatus() == DoorStatus.OPEN);
    Thread.sleep(4 * Elevator.oneSecond);
    Assert.assertTrue(
        "failure:problem with DoorClosing", dElevator.door.getDoorStatus() == DoorStatus.CLOSING);
    Thread.sleep(2 * Elevator.oneSecond);
    Assert.assertTrue(
        "failure:problem with DoorClosing", dElevator.door.getDoorStatus() == DoorStatus.CLOSE);
  }

  @Test
  public void testFullTripAndFIFOOrder() throws InterruptedException {
    // full use test with multiple target floors
    dElevator.addRequest(new ElevatorRequest(3, 2));
    Thread.sleep(400);
    Assert.assertTrue("failure:problem with full trip", dElevator.floor == 3);
    Assert.assertEquals(
        "failure: wrong altitude at destination",
        3 * Elevator.heightBetweenFloorsMeters,
        dElevator.altitude.getPosition(),
        0.01);
    Thread.sleep(500);
    Assert.assertTrue("failure:problem with full trip", dElevator.floor == 2);
    Assert.assertEquals(
        "failure: wrong altitude at destination",
        2 * Elevator.heightBetweenFloorsMeters,
        dElevator.altitude.getPosition(),
        0.01);
  }

  @Test
  public void testStopTerminatesElevatorCleanly() throws InterruptedException {
    dElevator.stop();
    Assert.assertFalse(dElevator.running);
  }
}

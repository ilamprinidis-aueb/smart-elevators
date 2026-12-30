package elevatorpackage.elevatorelements;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestMotor {
  private static final double SPEED = 2.0;
  private static final int ONE_SECOND = 100; // shortened "second" so door tests run fast
  private static final double DELTA = 0.001;

  private Motor motor;
  private ElevatorPosition position;
  private Door door;

  @Before
  public void setup() {
    position = new ElevatorPosition(0);
    door = new Door(2, 2);
    motor = new Motor(SPEED, position, door, ONE_SECOND, "A");
  }

  @Test
  public void startsOnWithClosedDoor() {
    Assert.assertEquals(SPEED, motor.getSpeed(), DELTA);
    Assert.assertEquals(Motor.MotorStatus.ON, motor.getMotorStatus());
    Assert.assertEquals(Door.DoorStatus.CLOSE, door.getDoorStatus());
  }

  @Test
  public void movesUpAndDown() {
    motor.moveElevator(1, 1.0);
    Assert.assertEquals(SPEED, position.getPosition(), DELTA);
    motor.moveElevator(-1, 1.0);
    Assert.assertEquals(0, position.getPosition(), DELTA);
  }

  @Test
  public void distanceIsProportionalToElapsedTime() {
    motor.moveElevator(1, 0.25);
    Assert.assertEquals(SPEED * 0.25, position.getPosition(), DELTA);
  }

  @Test
  public void doesNotMoveWhenOffAndMovesAgainWhenOn() {
    motor.setMotorStatus(Motor.MotorStatus.OFF);
    motor.moveElevator(1, 1.0);
    Assert.assertEquals(0, position.getPosition(), DELTA);

    motor.setMotorStatus(Motor.MotorStatus.ON);
    motor.moveElevator(1, 1.0);
    Assert.assertEquals(SPEED, position.getPosition(), DELTA);
  }

  @Test(timeout = 5000)
  public void opensAndClosesDoor() {
    motor.openDoor();
    Assert.assertEquals(Door.DoorStatus.OPEN, door.getDoorStatus());
    motor.closeDoor();
    Assert.assertEquals(Door.DoorStatus.CLOSE, door.getDoorStatus());
  }

  @Test(timeout = 5000)
  public void doorPassesThroughOpeningState() throws InterruptedException {
    Thread opener = new Thread(() -> motor.openDoor());
    opener.start();
    Thread.sleep(ONE_SECOND);
    Assert.assertEquals(Door.DoorStatus.OPENING, door.getDoorStatus());
    opener.join();
    Assert.assertEquals(Door.DoorStatus.OPEN, door.getDoorStatus());
  }

  @Test(expected = IllegalStateException.class)
  public void cannotOpenDoorThatIsNotClosed() {
    door.setDoorStatus(Door.DoorStatus.OPEN);
    motor.openDoor();
  }

  @Test(expected = IllegalStateException.class)
  public void cannotCloseDoorThatIsNotOpen() {
    motor.closeDoor();
  }
}

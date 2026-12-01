package elevatorpackage.elevatorelements;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestMotor {
    private Motor motor;
    private ElevatorPosition position;
    private Door door;
    private final double standardSpeed = 2;

    @Before
    public void setup() {
        position = new ElevatorPosition(0);
        door = new Door();
        motor = new Motor(standardSpeed, position, door, 50);
    }

    @Test
    public void testConstructorAndInitialState() {
        Assert.assertEquals("failure - wrong motor speed", standardSpeed, motor.getSpeed(), 0.001);
        Assert.assertEquals("failure - motor should start ON", Motor.MotorStatus.ON, motor.getMotorStatus());
        Assert.assertEquals("failure - door should start closed", Door.DoorStatus.CLOSE, door.getDoorStatus());
    }

    @Test
    public void testSetAndGetMotorStatus() {
        motor.setMotorStatus(Motor.MotorStatus.OFF);
        Assert.assertEquals("failure - motor status should be OFF", Motor.MotorStatus.OFF, motor.getMotorStatus());

        motor.setMotorStatus(Motor.MotorStatus.ON);
        Assert.assertEquals("failure - motor status should be ON", Motor.MotorStatus.ON, motor.getMotorStatus());
    }

    @Test
    public void testMoveElevatorUpAndDown() {
        double initialPos = position.getPosition();
        int fps = 10;

        motor.moveElevator(1, fps);
        Assert.assertEquals("failure - wrong upward displacement",
                initialPos + (standardSpeed / fps), position.getPosition(), 0.001);

        motor.moveElevator(-1, fps);
        Assert.assertEquals("failure - wrong downward displacement",
                initialPos, position.getPosition(), 0.001);
    }

    @Test(timeout = 10000)
    public void testOpenDoorsCompletesCycle() {
        motor.openDoors();
        Assert.assertEquals("failure - door should be closed after openDoors cycle",
                Door.DoorStatus.CLOSE, door.getDoorStatus());
    }
}
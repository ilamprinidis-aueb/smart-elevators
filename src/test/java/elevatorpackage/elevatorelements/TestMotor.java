package elevatorpackage.elevatorelements;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestMotor {
    private Motor motor;
    private final double standardSpeed = 2.5;

    @Before
    public void setup() {
        motor = new Motor(standardSpeed);
    }

    @Test
    public void testConstructorAndInitialState() {
        // Check initial speed and that motor starts ON
        Assert.assertEquals("failure - wrong motor speed", standardSpeed, motor.getSpeed(), 0.001);
        Assert.assertEquals("failure - motor should start ON", Motor.MotorStatus.ON, motor.getMotorStatus());
    }

    @Test
    public void testSetAndGetMotorStatus() {
        // Turn motor OFF and back ON
        motor.setMotorStatus(Motor.MotorStatus.OFF);
        Assert.assertEquals("failure - motor status should be OFF", Motor.MotorStatus.OFF, motor.getMotorStatus());
        motor.setMotorStatus(Motor.MotorStatus.ON);
        Assert.assertEquals("failure - motor status should be ON", Motor.MotorStatus.ON, motor.getMotorStatus());
    }
}
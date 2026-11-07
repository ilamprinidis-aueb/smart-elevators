package elevatorelements;

public class Motor {
    public static enum MotorStatus {
        ON, 
        OFF
    };

    private double speed; //m/s
    private MotorStatus motorStatus;

    public Motor(double speed) {
        this.speed = speed;
        motorStatus = MotorStatus.ON;
    }

    public double getSpeed() {
        return speed;
    }

    public void setMotorStatus(MotorStatus motorStatus) {
        this.motorStatus = motorStatus;
    }

    public MotorStatus getMotorStatus() {
        return motorStatus;
    }
}

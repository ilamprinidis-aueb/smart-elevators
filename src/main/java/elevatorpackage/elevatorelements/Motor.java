package elevatorpackage.elevatorelements;

public class Motor {
    public static enum MotorStatus {
        ON, 
        OFF
    };

    private double speed; // m/s
    private volatile MotorStatus motorStatus;

    public Motor(double speed) {
        this.speed = speed;
        motorStatus = MotorStatus.ON;
    }

    public double getSpeed() {
        return speed;
    }

    public synchronized void setMotorStatus(MotorStatus motorStatus) {
        this.motorStatus = motorStatus;
    }

    public synchronized MotorStatus getMotorStatus() {
        return motorStatus;
    }
}

package elevatorpackage.elevatorelements;

/**
 * 
 * Motor
 * The motor is tasked with
 * 1. Opening and closing the doors
 * 2. moving the elevator and changing its position
 */
public class Motor {
    public static enum MotorStatus {
        ON, 
        OFF
    };

    private double speed; // m/s
    private volatile MotorStatus motorStatus;
    private volatile ElevatorPosition position;
    private volatile Door door;
    private int oneSecond;

    public Motor(double speed, ElevatorPosition position, Door door, int oneSecond) {
        this.speed = speed;
        this.position = position;
        this.door = door;
        this.oneSecond = oneSecond;
        motorStatus = MotorStatus.ON;
    }

    public void moveElevator(int dir, int fps) {
        position.changePosition(speed / fps * dir);
        //if the elevator moves fps times in one second and its speed is speedm/s then
        //the elevator should move speed / fps each time
        //if dir == -1 : it moves downwards
        //if dir == 1 : it moves upwards 
    }

    public void openDoors() {
        try {
            door.setDoorStatus(Door.DoorStatus.OPENING);
            System.out.println("Elevator's doors opening");
            Thread.sleep(2 * oneSecond);

            door.setDoorStatus(Door.DoorStatus.OPEN);
            System.out.println("Elevator's doors open");
            Thread.sleep(4 * oneSecond);

            door.setDoorStatus(Door.DoorStatus.CLOSING);
            System.out.println("Elevator's doors closing");
            Thread.sleep(2 * oneSecond);

            door.setDoorStatus(Door.DoorStatus.CLOSE);
            System.out.println("Elevator's doors close");
        } catch (InterruptedException e) {
            System.out.println("Thread interrupted");
            Thread.currentThread().interrupt();
        }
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

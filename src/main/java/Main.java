import datastructures.*;

public class Main {
    public static void main(String[] args) {
        Elevator myElevator = new Elevator(10, 10, 10, 2); //2 m/s is the typical speed of an elevator

        Thread myThread = new Thread(myElevator);
        myThread.start();

        myElevator.setTargetFloor(2);
        myElevator.setTargetFloor(1);
        while(true) {
            try{
                Thread.sleep(100);
            }
            catch (InterruptedException e) {
                System.out.println("Thread Interrupted");
                Thread.currentThread().interrupt();
                break;
            }
            System.out.println(myElevator.getDirection());
            if(myElevator.getDirection() == Elevator.Direction.IDLE) {
                myElevator.stop();
                break;
            }
        }
    }
}
import datastructures.*;

public class Main {
    public static void main(String[] args) {
        Elevator myElevator = new Elevator(10, 10, 10, 2, 8080); //2 m/s is the typical speed of an elevator

        Thread myThread = new Thread(myElevator);
        myThread.start();

        int counter = 0;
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
            counter++;
            if(counter == 25) {
                myElevator.setTargetFloor(3);
            }
            System.out.println(myElevator.getFloor() + " " + myElevator.getDirection() + " " + myElevator.getDoorStatus());
            if(counter == 300) {
                myElevator.stop();
                break;
            }
        }
    }
}
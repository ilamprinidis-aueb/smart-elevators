import centralelements.CentralControl;
import elevatorpackage.Elevator;

public class Main {
    public static void main(String[] args) {
        CentralControl.callMe(); //Load singleton

        Elevator myElevator = new Elevator(1, 1, 1, 20, 8081); //2 m/s is the typical speed of an elevator

        Thread myThread = new Thread(myElevator);
        myThread.start();

    }
}
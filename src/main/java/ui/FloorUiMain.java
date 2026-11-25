package ui;

import ui.client.CentralClient;
import ui.model.RideResponseDto;

import java.util.Scanner;
// Main class for the floor interface, where the user can request an elevator to go to another floor
public class FloorUiMain {
    public static void main(String[] args) {
        int currentFloor = 0;
        String centralUrl = "http://localhost:8080";

        if (args.length > 0) {
            currentFloor = Integer.parseInt(args[0]);
        }
        if (args.length > 1) {
            centralUrl = args[1];
        }

        CentralClient client = new CentralClient(centralUrl);
        Scanner scanner = new Scanner(System.in);

        System.out.println("Floor UI - Floor " + currentFloor);
        System.out.println("Type 'exit' to quit.\n");

        while (true) {
            System.out.print("Enter destination floor: ");
            String input = scanner.nextLine().trim();

            if (input.equalsIgnoreCase("exit")) {
                break;
            }

            try {
                int destination = Integer.parseInt(input);

                if (destination == currentFloor) {
                    System.out.println("You are already on floor " + currentFloor + ".");
                    continue;
                }

                RideResponseDto response = client.sendRideRequest(currentFloor, destination);
                System.out.println("Assigned elevator: " + response.assignedElevator());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid floor number.");
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
                e.printStackTrace();
            }
        }

        scanner.close();
    }
}
package ui;

import ui.client.CentralClient;
import ui.model.RideResponseDto;
import ui.server.FloorUiServer;

import java.io.IOException;
import java.util.Scanner;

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

        int uiPort = args.length > 2 ? Integer.parseInt(args[2]) : 9000 + currentFloor;

        FloorUiServer floorServer = new FloorUiServer(currentFloor, uiPort);
        try {
            floorServer.start();
        } catch (IOException e) {
            System.out.println("Could not start FloorUiServer on port " + uiPort + ": " + e.getMessage());
            return;
        }

        CentralClient client = new CentralClient(centralUrl);
        Scanner scanner = new Scanner(System.in);

        System.out.println("Floor UI - Floor " + currentFloor);
        System.out.println("Type 'exit' to quit.\n");

        try {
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
                    if (response.assignedElevator() == null) {
                        System.out.println("No elevators are currently available.");
                    } else {
                        System.out.println("Assigned elevator: " + response.assignedElevator().toUpperCase());
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Please enter a valid floor number.");
                } catch (Exception e) {
                    System.out.println("Communication error: " + e.getMessage());
                }
            }
        } finally {
            floorServer.stop();
            scanner.close();
        }
    }
}
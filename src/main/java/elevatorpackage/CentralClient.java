package elevatorpackage;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/*
The Central Client does the Elevator -> Central Control communication
for registering and unregistering an elevator.
*/

public class CentralClient {

    // Outgoing JSON request for register (only elevatorId for now)
    public record RegisterRequest(String elevatorId) {}

    private final ObjectMapper mapper = new ObjectMapper();

    public void registerElevator(String elevatorId) throws InterruptedException {
        HttpClient client = HttpClient.newHttpClient();

        try {
            RegisterRequest payload = new RegisterRequest(elevatorId);
            String json = mapper.writeValueAsString(payload);
            System.out.println(json);

            String centralURI = "http://localhost:8080";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(centralURI + "/api/v1/central/elevators/register"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            System.out.println(response.statusCode() + " " + response.body());

        } catch (IOException e) {
            System.out.println(e.getMessage());
        }
    }

    public void unregisterElevator(String elevatorId) throws InterruptedException {
        HttpClient client = HttpClient.newHttpClient();

        try {
            String centralURI = "http://localhost:8080";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(centralURI + "/api/v1/central/elevators/" + elevatorId))
                    .DELETE()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            System.out.println(response.statusCode() + " " + response.body());

        } catch (IOException e) {
            System.out.println(e.getMessage());
        }
    }
}

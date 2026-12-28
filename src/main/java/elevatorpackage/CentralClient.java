package elevatorpackage;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import datastructures.Pair;

/*
The Central Client does the Elevator -> Central Control communication
for registering and unregistering an elevator.
*/

public class CentralClient {
  final String CENTRAL_URI = "http://localhost:8080";

  // Outgoing JSON request for register (only elevatorId for now)
  public record RegisterRequest(String elevatorId) {}

  private final ObjectMapper mapper = new ObjectMapper();

  public record RegisterResponse(int status, int minFloor, int maxFloor) {}

  public Pair<Integer, Integer> registerElevator(String elevatorId) throws InterruptedException {
    HttpClient client = HttpClient.newHttpClient();

    try {
      RegisterRequest payload = new RegisterRequest(elevatorId);
      String json = mapper.writeValueAsString(payload);
      System.out.println(json);

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(CENTRAL_URI + "/api/v1/central/elevators/register"))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(json))
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      System.out.println(response.statusCode() + " " + response.body());

      if (response.statusCode() == 201) {
        RegisterResponse body = mapper.readValue(response.body(), RegisterResponse.class);
        return new Pair<>(body.minFloor(), body.maxFloor());
      }

    } catch (IOException e) {
      System.out.println(e.getMessage());
    }

    return null;
  }

  public void unregisterElevator(String elevatorId) throws InterruptedException {
    HttpClient client = HttpClient.newHttpClient();

    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(CENTRAL_URI + "/api/v1/central/elevators/" + elevatorId))
              .DELETE()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      System.out.println(response.statusCode() + " " + response.body());
    } catch (IOException e) {
      System.out.println(e.getMessage());
    }
  }
}

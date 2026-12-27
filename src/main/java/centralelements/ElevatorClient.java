package centralelements;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/*
The elevator Client does the Central Control -> Elevator Control communication.
It's just a simple command of telling an elevator to go to a target floor.
*/

public class ElevatorClient {

  // Outgoing JSON request
  public record ElevatorRequest(int sourceFloor, int destinationFloor) {}

  private final ObjectMapper mapper = new ObjectMapper();

  // elevator a is listening on port 8081, b on 8082 etc...
  // XXX
  public void sendRequest(String elevatorId, int sourceFloor, int destinationFloor)
      throws InterruptedException {
    HttpClient client = HttpClient.newHttpClient();

    try {
      ElevatorRequest payload = new ElevatorRequest(sourceFloor, destinationFloor);
      String json = mapper.writeValueAsString(payload);
      System.out.println(json);

      // XXX

      if (elevatorId.length() > 1) {
        throw new IOException("Not single-letter index of elevator");
      }

      char c = elevatorId.charAt(0);
      int port =
          8081 - (int) 'A' + (int) c; // a listens to 8081, b to 8082 etc... -LIEEEES DECEPTIOOOOONS
      String elevatorURI = "http://localhost:" + port;

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(elevatorURI + "/api/v1/elevators/" + elevatorId + "/stops"))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(json))
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      System.out.println(response.statusCode() + " " + response.body());

    } catch (IOException e) {
      System.out.println(e.getMessage());
    }
  }

  // Only the field the central controller needs from GET /status
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ElevatorStatus(int currentFloor) {}

  /**
   * Asks the elevator for its status.
   *
   * @return the current floor of the elevator, or null if it does not answer correctly
   */
  public Integer getCurrentFloor(String elevatorId) {
    HttpClient client = HttpClient.newHttpClient();
    try {
      char c = elevatorId.charAt(0);
      int port = 8081 - (int) 'A' + (int) c;
      String elevatorURI = "http://localhost:" + port;

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(elevatorURI + "/api/v1/elevators/" + elevatorId + "/status"))
              .GET()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200) {
        return null;
      }
      return mapper.readValue(response.body(), ElevatorStatus.class).currentFloor();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return null;
    } catch (Exception e) {
      return null;
    }
  }

  // HealthCheck
  public boolean isAlive(String elevatorId) {
    HttpClient client = HttpClient.newHttpClient();
    try {
      char c = elevatorId.charAt(0);
      int port = 8081 - (int) 'A' + (int) c;
      String elevatorURI = "http://localhost:" + port;

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(elevatorURI + "/api/v1/elevators/" + elevatorId + "/status"))
              .GET()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      return response.statusCode() == 200;
    } catch (Exception e) { // TODO specify Exception thrown
      return false;
    }
  }

  // Check cost of request
  public long checkRequestCost(String elevatorId, int sourceFloor, int destinationFloor)
      throws InterruptedException {
    HttpClient client = HttpClient.newHttpClient();

    try {
      ElevatorRequest payload = new ElevatorRequest(sourceFloor, destinationFloor);
      String json = mapper.writeValueAsString(payload);
      System.out.println(json);

      // XXX

      if (elevatorId.length() > 1) {
        throw new IOException("Not single-letter index of elevator");
      }

      char c = elevatorId.charAt(0);
      int port =
          8081 - (int) 'A' + (int) c; // a listens to 8081, b to 8082 etc... -LIEEEES DECEPTIOOOOONS
      String elevatorURI = "http://localhost:" + port;

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(
                  URI.create(elevatorURI + "/api/v1/elevators/" + elevatorId + "/checkrequestcost"))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(json))
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      System.out.println(response.statusCode() + " " + response.body());
      return Long.parseLong(response.body());

    } catch (IOException e) {
      System.out.println(e.getMessage());
      return -1;
    }
  }
}

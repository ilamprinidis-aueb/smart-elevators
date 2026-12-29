package elevatorpackage;

import com.fasterxml.jackson.databind.ObjectMapper;
import datastructures.Pair;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/*
The Central Client does the Elevator -> Central Control communication
for registering and unregistering an elevator.
*/
public class CentralClient {
  private static final String DEFAULT_CENTRAL_URI = "http://localhost:8080";
  private static final Duration TIMEOUT = Duration.ofSeconds(2);

  private final String centralUri;
  private final HttpClient client;
  private final ObjectMapper mapper;

  // Outgoing JSON request for register (only elevatorId for now)
  public record RegisterRequest(String elevatorId) {}

  public record RegisterResponse(int status, int minFloor, int maxFloor) {}

  public CentralClient() {
    this(DEFAULT_CENTRAL_URI);
  }

  public CentralClient(String centralUri) {
    this.centralUri = centralUri;
    this.client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    this.mapper = new ObjectMapper();
  }

  public Pair<Integer, Integer> registerElevator(String elevatorId) throws InterruptedException {
    if (elevatorId == null || elevatorId.isBlank()) {
      return null;
    }

    try {
      RegisterRequest payload = new RegisterRequest(elevatorId);
      String json = mapper.writeValueAsString(payload);
      System.out.println(json);

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(centralUri + "/api/v1/central/elevators/register"))
              .header("Content-Type", "application/json")
              .timeout(TIMEOUT)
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

  public boolean unregisterElevator(String elevatorId) throws InterruptedException {
    if (elevatorId == null || elevatorId.isBlank()) {
      return false;
    }

    try {
      String encodedId = URLEncoder.encode(elevatorId, StandardCharsets.UTF_8);

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(centralUri + "/api/v1/central/elevators/" + encodedId))
              .timeout(TIMEOUT)
              .DELETE()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      System.out.println(response.statusCode() + " " + response.body());
      return response.statusCode() == 200;
    } catch (IOException e) {
      System.out.println(e.getMessage());
      return false;
    }
  }
}
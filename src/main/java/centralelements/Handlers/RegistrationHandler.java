// https://claude.ai/share/2c525902-2b9a-4d46-98e6-6d671b656674
package centralelements.Handlers;

import centralelements.DispatchAlgorithm;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.NoSuchElementException;

/** RegistrationHandler Handles Registration and Deletion of elevators See api-specification.md */
public class RegistrationHandler implements HttpHandler {
  // The dispatchAlgorithm needs to be informed for registered elevators
  DispatchAlgorithm dispatchAlgorithm;
  private final int minFloor, maxFloor;

  public RegistrationHandler(DispatchAlgorithm dispatchAlgorithm, int minFloor, int maxFloor) {
    this.dispatchAlgorithm = dispatchAlgorithm;
    this.minFloor = minFloor;
    this.maxFloor = maxFloor;
  }

  ObjectMapper mapper = new ObjectMapper(); // Reuse one instance across requests (thread-safe)

  String registrationPath = "/api/v1/central/elevators/register";
  String removalPath = "/api/v1/central/elevators/"; // +id of the elevator

  public record RegisterRequest(String elevatorId) {}

  private record RegisterResponse(int status, int minFloor, int maxFloor) {}

  @Override
  public void handle(HttpExchange exchange) throws IOException {
    String method = exchange.getRequestMethod();
    String path = exchange.getRequestURI().getPath();
    String responseBody = "";
    int statusCode;

    if ("POST".equalsIgnoreCase(method) && path.equals(registrationPath)) {
      try (InputStream is = exchange.getRequestBody()) {
        RegisterRequest req = mapper.readValue(is, RegisterRequest.class);
        if (req.elevatorId() == null || req.elevatorId().isBlank()) {
          statusCode = 400;
          responseBody = mapper.writeValueAsString(new RegisterResponse(statusCode, minFloor, maxFloor));
        } else {
          System.out.println("Registered elevator: " + req.elevatorId());
          dispatchAlgorithm.registerElevator(req.elevatorId);
          statusCode = 201;
          responseBody = mapper.writeValueAsString(new RegisterResponse(statusCode, minFloor, maxFloor));
        }
      } catch (IOException e) {
        statusCode = 400;
        responseBody = mapper.writeValueAsString(new RegisterResponse(statusCode, minFloor, maxFloor));
        System.err.println("Invalid register JSON payload: " + e.getMessage());
      }
    } else if ("DELETE".equalsIgnoreCase(method) && path.startsWith(removalPath + "/")) {
      // get everything after the /
      String elevatorId = path.substring((removalPath + "/").length());
      // WARNING
      try {
        dispatchAlgorithm.unregisterElevator(elevatorId);
        statusCode = 200;
        responseBody = mapper.writeValueAsString(new RegisterResponse(statusCode, minFloor, maxFloor));
        System.out.println("Unregistered elevator: " + elevatorId);
      } catch (NoSuchElementException e) {
        statusCode = 404;
        responseBody = mapper.writeValueAsString(new RegisterResponse(statusCode, minFloor, maxFloor));
      }
    } else if (path.equals(registrationPath)) {
      statusCode = 405;
      responseBody = mapper.writeValueAsString(new RegisterResponse(statusCode, minFloor, maxFloor));
      System.err.print("Wrong verb.");
    } else {
      statusCode = 404;
      responseBody = mapper.writeValueAsString(new RegisterResponse(statusCode, minFloor, maxFloor));
      System.err.print("Registration handler got handled a non-registration/removal request.");
    }

    byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);

    exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
    exchange.sendResponseHeaders(statusCode, response.length);

    try (OutputStream os = exchange.getResponseBody()) {
      os.write(response);
    }
  }
}

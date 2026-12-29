package elevatorpackage.Handlers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import elevatorpackage.Elevator;
import elevatorpackage.Elevator.ElevatorRequest;
import elevatorpackage.Elevator.ElevatorStatusResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class ElevatorHandler implements HttpHandler {

  private final String elevatorId;
  private final Elevator elevator;
  private final String basePath;
  private final String statusPath;
  private final String stopsPath;
  private final String checkRequestCostPath;

  private final ObjectMapper mapper = new ObjectMapper();

  public ElevatorHandler(String elevatorId, Elevator elevator) {
    if (elevatorId == null || elevatorId.isBlank() || elevator == null) {
      throw new IllegalArgumentException("elevatorId and elevator must not be null or blank.");
    }
    this.elevatorId = elevatorId;
    this.elevator = elevator;
    this.basePath = "/api/v1/elevators/" + this.elevatorId;
    this.statusPath = basePath + "/status";
    this.stopsPath = basePath + "/stops";
    this.checkRequestCostPath = basePath + "/checkrequestcost";
  }

  @Override
  public void handle(HttpExchange exchange) throws IOException {
    String path = exchange.getRequestURI().getPath();
    String method = exchange.getRequestMethod();
    String responseBody;
    int statusCode;

    if ("GET".equalsIgnoreCase(method) && path.equals(statusPath)) {
      // GET: Returns the elevator status in JSON format
      try {
        ElevatorStatusResponse statusResponse = elevator.getElevatorStatus();
        statusCode = 200;
        responseBody = mapper.writeValueAsString(statusResponse);
      } catch (Exception e) {
        statusCode = 500;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Error getting elevator status: " + e.getMessage());
      }
    } else if ("POST".equalsIgnoreCase(method) && path.equals(stopsPath)) {
      // POST: Reads the JSON body and adds the request to the elevator
      try (InputStream is = exchange.getRequestBody()) {
        ElevatorRequest request = mapper.readValue(is, ElevatorRequest.class);
        if (request == null || !elevator.addRequest(request)) {
          statusCode = 400;
        } else {
          statusCode = 200;
        }
        responseBody = mapper.writeValueAsString(statusCode);
      } catch (IOException e) {
        statusCode = 400;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Invalid JSON payload: " + e.getMessage());
      } catch (Exception e) {
        statusCode = 500;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Unknown exception: " + e.getMessage());
      }
    } else if ("POST".equalsIgnoreCase(method) && path.equals(checkRequestCostPath)) {
      // POST: Calculates the estimated cost of an incoming request
      try (InputStream is = exchange.getRequestBody()) {
        ElevatorRequest request = mapper.readValue(is, ElevatorRequest.class);
        if (request == null) {
          statusCode = 400;
          responseBody = mapper.writeValueAsString(statusCode);
        } else {
          statusCode = 200;
          responseBody = mapper.writeValueAsString(elevator.checkRequestCost(request));
        }
      } catch (IOException e) {
        statusCode = 400;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Invalid JSON payload: " + e.getMessage());
      } catch (Exception e) {
        statusCode = 500;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Unknown exception: " + e.getMessage());
      }
    } else if (path.equals(stopsPath)
        || path.equals(statusPath)
        || path.equals(checkRequestCostPath)) {
      statusCode = 405;
      responseBody = mapper.writeValueAsString(statusCode);
      System.err.println("Method Not Allowed");
    } else {
      statusCode = 404;
      responseBody = mapper.writeValueAsString(statusCode);
      System.err.println("Unknown path");
    }

    byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);

    exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
    exchange.sendResponseHeaders(statusCode, response.length);

    try (OutputStream os = exchange.getResponseBody()) {
      os.write(response);
    }
  }
}
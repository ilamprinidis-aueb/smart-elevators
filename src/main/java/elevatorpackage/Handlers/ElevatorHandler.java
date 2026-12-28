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

  private String elevatorId;
  private Elevator elevator;
  String basePath;
  String statusPath;
  String stopsPath;
  String checkRequestCostPath;

  ObjectMapper mapper = new ObjectMapper();

  public ElevatorHandler(String elevatorId, Elevator elevator) {
    this.elevatorId = elevatorId;
    this.elevator = elevator;
    basePath = "/api/v1/elevators/" + this.elevatorId;
    statusPath = basePath + "/status";
    stopsPath = basePath + "/stops";
    checkRequestCostPath = basePath + "/checkrequestcost";
  }

  @Override
  public void handle(HttpExchange exchange) throws IOException {
    String path = exchange.getRequestURI().getPath();
    String method = exchange.getRequestMethod();
    String responseBody = "";
    int statusCode = 200;

    if ("GET".equalsIgnoreCase(method) && path.equals(statusPath)) { // return elevator Status
      // GET: Returns the elevator status in JSON format
      ElevatorStatusResponse statusResponse = elevator.getElevatorStatus();
      responseBody = mapper.writeValueAsString(statusResponse);
      statusCode = 200;
    } else if ("POST".equalsIgnoreCase(method)
        && path.equals(stopsPath)) { // add request to elevator
      // POST: Reads the JSON body and adds the target
      try (InputStream is = exchange.getRequestBody()) {
        ElevatorRequest request = mapper.readValue(is, ElevatorRequest.class);
        if (elevator.addRequest(request)) {
          statusCode = 200;
        } else {
          statusCode = 400;
        }
        responseBody = mapper.writeValueAsString(200);
      } catch (IOException e) {
        statusCode = 400;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Invalid JSON payload: " + e.getMessage());
      } catch (Exception e) {
        statusCode = 500;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Unknown exception: " + e.getMessage());
      }
    } else if ("POST".equalsIgnoreCase(method)
        && path.equals(checkRequestCostPath)) { // check the cost of an incoming request
      try (InputStream is = exchange.getRequestBody()) {
        ElevatorRequest request = mapper.readValue(is, ElevatorRequest.class);

        statusCode = 200;
        responseBody = mapper.writeValueAsString(elevator.checkRequestCost(request));
      } catch (IOException e) {
        statusCode = 400;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Invalid JSON payload: " + e.getMessage());
      } catch (Exception e) {
        statusCode = 500;
        responseBody = mapper.writeValueAsString(statusCode);
        System.err.println("Unknown exception: " + e.getMessage());
      }
    } else if (path.equals(stopsPath) || path.equals(statusPath)) {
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

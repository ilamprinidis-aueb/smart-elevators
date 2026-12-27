package centralelements.Handlers;

import centralelements.Metrics;
import centralelements.SystemState;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * SystemHandler Handles the configuration, status and metrics endpoints of the central controller.
 * See api-specification.md sections 2.2, 2.3 and 2.4.
 */
public class SystemHandler implements HttpHandler {
  public static final String CONFIG_PATH = "/api/v1/central/config";
  public static final String STATUS_PATH = "/api/v1/central/status";
  public static final String METRICS_PATH = "/api/v1/central/metrics";

  private final SystemState state;
  private final ObjectMapper mapper = new ObjectMapper();

  public record ConfigRequest(Integer totalElevators, Integer totalFloors) {}

  public record StatusCodeResponse(int status) {}

  public record SystemStatusResponse(String status, int timestamp) {}

  public SystemHandler(SystemState state) {
    this.state = state;
  }

  @Override
  public void handle(HttpExchange exchange) throws IOException {
    String method = exchange.getRequestMethod();
    String path = exchange.getRequestURI().getPath();
    int statusCode;
    Object body;

    switch (path) {
      case CONFIG_PATH -> {
        if ("PUT".equalsIgnoreCase(method)) {
          statusCode = configure(exchange);
        } else {
          statusCode = 405;
        }
        body = new StatusCodeResponse(statusCode);
      }
      case STATUS_PATH -> {
        if ("GET".equalsIgnoreCase(method)) {
          statusCode = 200;
          body = new SystemStatusResponse(state.getStatus().name(), state.getTimestampSeconds());
        } else {
          statusCode = 405;
          body = new StatusCodeResponse(statusCode);
        }
      }
      case METRICS_PATH -> {
        if ("GET".equalsIgnoreCase(method)) {
          statusCode = 200;
          Metrics.Snapshot snapshot = state.getMetrics().snapshot();
          body = snapshot;
        } else {
          statusCode = 405;
          body = new StatusCodeResponse(statusCode);
        }
      }
      default -> {
        statusCode = 404;
        body = new StatusCodeResponse(statusCode);
      }
    }

    byte[] response = mapper.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
    exchange.sendResponseHeaders(statusCode, response.length);
    try (OutputStream os = exchange.getResponseBody()) {
      os.write(response);
    }
  }

  /** Reads the new configuration and applies it. Returns the HTTP status code. */
  private int configure(HttpExchange exchange) {
    try (InputStream is = exchange.getRequestBody()) {
      ConfigRequest req = mapper.readValue(is, ConfigRequest.class);
      if (req == null || req.totalElevators() == null || req.totalFloors() == null) {
        return 400;
      }
      if (!state.configure(req.totalElevators(), req.totalFloors())) {
        return 400;
      }
      System.out.println(
          "New configuration: "
              + req.totalElevators()
              + " elevators, "
              + req.totalFloors()
              + " floors (metrics reset)");
      return 200;
    } catch (IOException e) {
      System.err.println("Invalid config JSON payload: " + e.getMessage());
      return 400;
    }
  }
}

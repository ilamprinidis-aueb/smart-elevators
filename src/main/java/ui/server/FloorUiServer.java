package ui.server;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import ui.model.FloorMessageDto;
import ui.model.StatusResponseDto;

public class FloorUiServer {
  private final int port;
  private final int floor;
  private final ObjectMapper objectMapper;
  private HttpServer server;
  private volatile String activeMessage;

  public FloorUiServer(int floor, int port) {
    if (port < 0 || port > 65535) {
      throw new IllegalArgumentException("Port must be between 0 and 65535.");
    }
    this.floor = floor;
    this.port = port;
    this.objectMapper =
        new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  public void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress(port), 0);
    String endpointPath = "/api/v1/ui/" + floor + "/message";

    server.createContext(endpointPath, new MessageHandler(endpointPath));
    server.setExecutor(null);
    server.start();

    System.out.println("FloorUiServer listening at http://localhost:" + getPort() + endpointPath);
  }

  public void stop() {
    if (server != null) {
      server.stop(0);
      System.out.println("FloorUiServer for floor " + floor + " stopped.");
    }
  }

  public int getPort() {
    return server != null ? server.getAddress().getPort() : port;
  }

  public String getActiveMessage() {
    return activeMessage;
  }

  private int processMessageRequest(InputStream requestBody) {
    try {
      JsonNode root = objectMapper.readTree(requestBody);
      if (root == null || !root.isObject() || !root.has("message")) {
        return 400;
      }

      JsonNode messageNode = root.get("message");
      if (!messageNode.isNull() && !messageNode.isTextual()) {
        return 400;
      }

      FloorMessageDto incoming = objectMapper.treeToValue(root, FloorMessageDto.class);
      handleFloorMessage(incoming.message());
      return 200;
    } catch (IOException e) {
      return 400;
    }
  }

  private class MessageHandler implements HttpHandler {
    private final String expectedPath;

    private MessageHandler(String expectedPath) {
      this.expectedPath = expectedPath;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
      String method = exchange.getRequestMethod();
      String requestPath = exchange.getRequestURI().getPath();
      int statusCode;

      if (!requestPath.equals(expectedPath)) {
        statusCode = 404;
      } else if (!"POST".equalsIgnoreCase(method)) {
        statusCode = 405;
      } else {
        try (InputStream requestBody = exchange.getRequestBody()) {
          statusCode = processMessageRequest(requestBody);
        }
      }

      String responseJson = objectMapper.writeValueAsString(new StatusResponseDto(statusCode));
      byte[] responseBytes = responseJson.getBytes(StandardCharsets.UTF_8);

      exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
      exchange.sendResponseHeaders(statusCode, responseBytes.length);

      try (OutputStream responseStream = exchange.getResponseBody()) {
        responseStream.write(responseBytes);
      }
    }
  }

  private void handleFloorMessage(String message) {
    if (message == null) {
      activeMessage = null;
      System.out.println("\n[Floor " + floor + "] System returned to normal operation.");
    } else {
      activeMessage = message;
      System.out.println("\n[ALERT - Floor " + floor + "] " + activeMessage);
    }
  }
}

package ui.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import ui.model.FloorMessageDto;
import ui.model.StatusResponseDto;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class FloorUiServer {
    private final int port;
    private final int floor;
    private final ObjectMapper objectMapper;
    private HttpServer server;
    private volatile String activeMessage;

    public FloorUiServer(int floor, int port) {
        this.floor = floor;
        this.port = port;
        this.objectMapper = new ObjectMapper();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        String endpointPath = "/api/v1/ui/" + floor + "/message";

        server.createContext(endpointPath, new MessageHandler(endpointPath));
        server.setExecutor(null);
        server.start();

        System.out.println("FloorUiServer listening at http://localhost:" + port + endpointPath);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            System.out.println("FloorUiServer for floor " + floor + " stopped.");
        }
    }

    public String getActiveMessage() {
        return activeMessage;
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
                    FloorMessageDto incoming = objectMapper.readValue(requestBody, FloorMessageDto.class);
                    handleFloorMessage(incoming.message());
                    statusCode = 200;
                } catch (IOException e) {
                    statusCode = 400;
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
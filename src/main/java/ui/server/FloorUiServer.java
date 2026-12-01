package ui.server;
import java.io.IOException;
import ui.model.FloorMessageDto;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

public class FloorUiServer {
    private final int floor;
    private final int port;
    private final ObjectMapper objectMapper;
    private HttpServer server;

    public FloorUiServer(int floor, int port) {
        this.floor = floor;
        this.port = port;
        this.objectMapper = new ObjectMapper();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        String path = "/api/v1/ui/" + floor + "/message";

        server.createContext(path, this::handleMessage);
        server.start();
        System.out.println("UI Server listening on port " + port + " (" + path + ")");
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handleMessage(HttpExchange exchange) throws IOException {
        // Δεχόμαστε μόνο POST αιτήματα
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 400, "{\"status\": 400}");
            return;
        }

        try {
            // Διαβάζουμε το JSON και το μετατρέπουμε σε FloorMessageDto
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            FloorMessageDto dto = objectMapper.readValue(body, FloorMessageDto.class);

            if (dto.message() == null) {
                System.out.println("\n[INFO] Επαναφορά σε φυσιολογική λειτουργία.");
            } else {
                System.out.println("\n[ALERT] Μήνυμα από Κεντρικό: " + dto.message());
            }

            sendResponse(exchange, 200, "{\"status\": 200}");
        } catch (Exception e) {
            sendResponse(exchange, 400, "{\"status\": 400}");
        }
    }

    private void sendResponse(HttpExchange exchange, int statusCode, String jsonResponse) throws IOException {
        byte[] bytes = jsonResponse.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}

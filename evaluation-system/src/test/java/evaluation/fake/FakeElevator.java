package evaluation.fake;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Ψεύτικος ανελκυστήρας για τα tests του TS.
 * "Τηλεμεταφέρεται": σε κάθε GET /status πηγαίνει στην επόμενη στάση της ουράς και ανοίγει πόρτες.
 * Έτσι τα tests δεν περιμένουν πραγματική κίνηση.
 */
public class FakeElevator implements AutoCloseable {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final String id;
    private final HttpServer server;
    private final Deque<Integer> stops = new ArrayDeque<>();
    private int currentFloor;
    private boolean doorsOpen;

    public FakeElevator(String id) throws IOException {
        this.id = id;
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/elevators/" + id, this::handle);
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public synchronized void addStop(int floor) {
        stops.add(floor);
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.endsWith("/status") && "GET".equals(ex.getRequestMethod())) {
            reply(ex, 200, statusJson());
        } else if (path.endsWith("/stops") && "POST".equals(ex.getRequestMethod())) {
            try {
                JsonNode body = JSON.readTree(ex.getRequestBody());
                if (!body.path("sourceFloor").isInt() || !body.path("destinationFloor").isInt()) {
                    reply(ex, 400, "{\"status\":400}");
                    return;
                }
                addStop(body.get("sourceFloor").asInt());
                addStop(body.get("destinationFloor").asInt());
                reply(ex, 200, "{\"status\":200}");
            } catch (IOException e) {
                reply(ex, 400, "{\"status\":400}");
            }
        } else {
            reply(ex, 404, "{\"status\":404}");
        }
    }

    private synchronized String statusJson() {
        Integer next = stops.poll();
        if (next != null) {
            currentFloor = next;
            doorsOpen = true;
        } else {
            doorsOpen = false;
        }
        return String.format("{\"elevatorId\":\"%s\",\"operatingState\":\"NORMAL\",\"currentFloor\":%d,"
                        + "\"direction\":\"IDLE\",\"doorState\":\"%s\",\"currentWeightKg\":0.0,\"nextStops\":%s}",
                id, currentFloor, doorsOpen ? "OPEN" : "CLOSE", stops.toString().replace(" ", ""));
    }

    static void reply(HttpExchange ex, int code, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}

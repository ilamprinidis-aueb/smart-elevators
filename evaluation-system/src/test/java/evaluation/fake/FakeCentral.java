package evaluation.fake;

import java.io.IOException;
import java.net.InetSocketAddress;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Ψεύτικο Κεντρικό Σύστημα για τα tests του TS.
 * Αναθέτει κάθε επιβάτη στον ανελκυστήρα που του δώσαμε και του στέλνει τις στάσεις.
 * Με misbehave = true απαντά 500 αντί για 400 σε μη έγκυρο όροφο, για να δούμε ότι ο έλεγχος το πιάνει.
 * Με onlyRequests = true μοιάζει με τον CC της ομάδας (30/11): έχει μόνο το POST /requests
 * και απαντά 400 σε κάθε άλλη διεύθυνση του /api/v1/central.
 */
public class FakeCentral implements AutoCloseable {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpServer server;
    private final FakeElevator elevator;
    private final String elevatorId;
    private final boolean misbehave;
    private final boolean onlyRequests;
    private int totalFloors = 20;

    public FakeCentral(FakeElevator elevator, String elevatorId, boolean misbehave) throws IOException {
        this(elevator, elevatorId, misbehave, false);
    }

    public FakeCentral(FakeElevator elevator, String elevatorId, boolean misbehave, boolean onlyRequests)
            throws IOException {
        this.elevator = elevator;
        this.elevatorId = elevatorId;
        this.misbehave = misbehave;
        this.onlyRequests = onlyRequests;
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/central", this::handle);
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            if (onlyRequests && !(path.endsWith("/requests") && method.equals("POST"))) {
                FakeElevator.reply(ex, 400, "{\"status\":400,\"assignedElevator\":\"none\"}");
            } else if (path.endsWith("/status") && method.equals("GET")) {
                FakeElevator.reply(ex, 200, "{\"status\":\"OPERATIONAL\",\"timestamp\":0}");
            } else if (path.endsWith("/metrics") && method.equals("GET")) {
                FakeElevator.reply(ex, 200, "{\"averageWaitTimeSeconds\":0,\"averageJourneyTimeSeconds\":0,"
                        + "\"maxWaitTimeSeconds\":0,\"overloadedRejections\":0}");
            } else if (path.endsWith("/config") && method.equals("PUT")) {
                JsonNode body = JSON.readTree(ex.getRequestBody());
                int elevators = body.path("totalElevators").asInt(0);
                int floors = body.path("totalFloors").asInt(0);
                if (elevators < 1 || floors < 1) {
                    FakeElevator.reply(ex, 400, "{\"status\":400}");
                    return;
                }
                totalFloors = floors;
                FakeElevator.reply(ex, 200, "{\"status\":200}");
            } else if (path.endsWith("/requests") && method.equals("POST")) {
                JsonNode body = JSON.readTree(ex.getRequestBody());
                int from = body.path("sourceFloor").asInt(Integer.MIN_VALUE);
                int to = body.path("destinationFloor").asInt(Integer.MIN_VALUE);
                if (!valid(from) || !valid(to)) {
                    FakeElevator.reply(ex, misbehave ? 500 : 400, "{\"status\":400}");
                    return;
                }
                elevator.addStop(from);
                elevator.addStop(to);
                FakeElevator.reply(ex, 200, "{\"status\":200,\"assignedElevator\":\"" + elevatorId + "\"}");
            } else {
                FakeElevator.reply(ex, 404, "{\"status\":404}");
            }
        } catch (IOException e) { // χαλασμένο JSON
            FakeElevator.reply(ex, 400, "{\"status\":400}");
        }
    }

    private boolean valid(int floor) {
        return floor > -10 && floor < totalFloors;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}

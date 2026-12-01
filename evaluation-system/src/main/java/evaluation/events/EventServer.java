package evaluation.events;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import evaluation.api.ElevatorStatus;

/**
 * Το "κουδούνι" του TS: δέχεται REST ΑΠΟ τους ανελκυστήρες (απαίτηση του μαθήματος).
 *
 *   POST /api/v1/evaluation/events
 *   σώμα: ίδιο με την απάντηση του GET /api/v1/elevators/{id}/status
 *         υποχρεωτικά: elevatorId (κείμενο), currentFloor (ακέραιος), doorState (κείμενο)
 *   απάντηση: 200 {"status":200}, ή 400 {"status":400} αν λείπει κάτι, ή 405 για άλλη μέθοδο
 *
 * Ο ανελκυστήρας στέλνει την κατάστασή του κάθε φορά που αλλάζει (όροφος, πόρτες, κατεύθυνση).
 * Έτσι το TS μαθαίνει τι έγινε τη στιγμή που έγινε, αντί να ρωτάει κάθε δευτερόλεπτο (polling).
 */
public class EventServer implements AutoCloseable {

    public static final String PATH = "/api/v1/evaluation/events";

    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final HttpServer server;
    private final ExecutorService threads = Executors.newFixedThreadPool(4);
    private final Consumer<ElevatorStatus> sink;
    private final AtomicInteger received = new AtomicInteger();
    private final AtomicInteger rejected = new AtomicInteger();

    /**
     * @param port port στο οποίο ακούει (0 = οποιοδήποτε ελεύθερο, για τα tests)
     * @param sink ποιος παίρνει κάθε έγκυρη κατάσταση (στο σενάριο: ο TripTracker)
     */
    public EventServer(int port, Consumer<ElevatorStatus> sink) throws IOException {
        this.sink = sink;
        this.server = HttpServer.create(new InetSocketAddress(port), 0); // όλες οι διευθύνσεις του υπολογιστή
        server.createContext(PATH, this::handle);
        server.setExecutor(threads);
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    /** Πόσα έγκυρα γεγονότα ήρθαν. */
    public int received() {
        return received.get();
    }

    /** Πόσα απορρίφθηκαν με 400 (λάθος ή ελλιπές JSON). */
    public int rejected() {
        return rejected.get();
    }

    private void handle(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("POST")) {
            reply(ex, 405);
            return;
        }
        ElevatorStatus status;
        try {
            JsonNode body = json.readTree(ex.getRequestBody());
            // Ελέγχουμε πρώτα τα υποχρεωτικά πεδία: αν λείπει το currentFloor, η Java θα έβαζε σιωπηλά 0.
            if (body == null || !body.path("elevatorId").isTextual() || body.get("elevatorId").asText().isBlank()
                    || !body.path("currentFloor").isInt() || !body.path("doorState").isTextual()) {
                rejected.incrementAndGet();
                reply(ex, 400);
                return;
            }
            status = json.treeToValue(body, ElevatorStatus.class);
        } catch (IOException e) { // χαλασμένο JSON
            rejected.incrementAndGet();
            reply(ex, 400);
            return;
        }
        received.incrementAndGet();
        sink.accept(status);
        reply(ex, 200);
    }

    private static void reply(HttpExchange ex, int code) throws IOException {
        byte[] bytes = ("{\"status\":" + code + "}").getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
        threads.shutdownNow();
    }
}

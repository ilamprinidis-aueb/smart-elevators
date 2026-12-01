package evaluation.reference;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import evaluation.api.CentralMetrics;
import evaluation.api.ElevatorStatus;
import evaluation.api.StatusOnlyResponse;
import evaluation.client.HttpJson;
import evaluation.events.EventServer;

/**
 * Σύστημα αναφοράς: ένα απλό Κεντρικό Σύστημα και προσομοιωμένοι ανελκυστήρες που ακολουθούν
 * ΑΚΡΙΒΩΣ το api-specification.md.
 *
 * Χρησιμεύει για δύο πράγματα:
 *  1. να δοκιμάζουμε ολόκληρο το TS (και τα σενάρια) πριν είναι έτοιμα τα πραγματικά υποσυστήματα,
 *  2. ως "baseline": ο αλγόριθμός του είναι σκόπιμα απλός (ο λιγότερο φορτωμένος / πιο κοντινός
 *     ανελκυστήρας, στάσεις με σειρά άφιξης), ώστε να συγκρίνουμε μαζί του τον αλγόριθμο της ομάδας.
 *
 * Δεν αντικαθιστά τον CC της ομάδας. Όλα τα endpoints εξυπηρετούνται από το ίδιο port.
 *
 * Αν δοθεί η διεύθυνση του TS (--ts), οι ανελκυστήρες στέλνουν και μόνοι τους την κατάστασή τους
 * σε κάθε αλλαγή (POST /api/v1/evaluation/events), όπως προτείνουμε να κάνουν και οι πραγματικοί.
 */
public class ReferenceSystem implements AutoCloseable {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpServer server;
    private final ExecutorService httpThreads = Executors.newFixedThreadPool(8);
    private final long floorMs;
    private final long doorMs;

    // Η κατάσταση αλλάζει σε κάθε PUT /config. Την προστατεύει το lock του αντικειμένου (synchronized).
    private final Map<String, SimElevator> elevators = new LinkedHashMap<>();
    private final List<Ride> rides = new ArrayList<>();
    private ScheduledExecutorService ticker;
    private int totalFloors;
    private volatile long startMs;

    // Αποστολή γεγονότων στο TS (null = δεν στέλνουμε). Ένα thread, ώστε τα γεγονότα να φτάνουν με τη σειρά τους.
    private final String eventsUrl;
    private final HttpJson http = new HttpJson(Duration.ofSeconds(2));
    private final ExecutorService pusher = Executors.newSingleThreadExecutor();
    private final Map<String, String> lastSent = new ConcurrentHashMap<>();

    /** Μια διαδρομή όπως την καταγράφει ο CC, για τα δικά του metrics. */
    private static final class Ride {
        final String elevator;
        final int source;
        final int destination;
        final long t0;
        Long t1;
        Long t2;

        Ride(String elevator, int source, int destination, long t0) {
            this.elevator = elevator;
            this.source = source;
            this.destination = destination;
            this.t0 = t0;
        }
    }

    /**
     * @param port    port (0 = οποιοδήποτε ελεύθερο)
     * @param floorMs πόσα ms κάνει ο ανελκυστήρας για έναν όροφο
     * @param doorMs  πόσα ms μένουν ανοιχτές οι πόρτες
     */
    public ReferenceSystem(int port, long floorMs, long doorMs) throws IOException {
        this(port, floorMs, doorMs, null);
    }

    /** @param tsUrl διεύθυνση του TS, π.χ. http://127.0.0.1:9000 (null = δεν στέλνουμε γεγονότα) */
    public ReferenceSystem(int port, long floorMs, long doorMs, String tsUrl) throws IOException {
        this.eventsUrl = tsUrl == null ? null : tsUrl + EventServer.PATH;
        this.floorMs = floorMs;
        this.doorMs = doorMs;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/v1/central", this::handleCentral);
        server.createContext("/api/v1/elevators", this::handleElevator);
        server.setExecutor(httpThreads);
        configure(4, 20);
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public String url() {
        return "http://127.0.0.1:" + port();
    }

    long elapsedMs() {
        return System.currentTimeMillis() - startMs;
    }

    // ---------------- λογική ----------------

    synchronized void configure(int totalElevators, int floors) {
        if (ticker != null) {
            ticker.shutdownNow();
        }
        elevators.clear();
        rides.clear();
        lastSent.clear();
        totalFloors = floors;
        startMs = System.currentTimeMillis();
        for (int i = 0; i < totalElevators; i++) {
            String id = String.valueOf((char) ('A' + i));
            elevators.put(id, new SimElevator(id, this::onDoorsOpen, this::elapsedMs, doorMs));
        }
        List<SimElevator> all = List.copyOf(elevators.values());
        ticker = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "reference-elevators");
            t.setDaemon(true);
            return t;
        });
        ticker.scheduleAtFixedRate(() -> {
            all.forEach(SimElevator::tick);
            sendChanges(all);
        }, floorMs, floorMs, TimeUnit.MILLISECONDS);
    }

    /** Για κάθε ανελκυστήρα που άλλαξε όροφο, πόρτες ή κατεύθυνση, στέλνει την κατάστασή του στο TS. */
    private void sendChanges(List<SimElevator> all) {
        if (eventsUrl == null) {
            return;
        }
        for (SimElevator e : all) {
            ElevatorStatus s = e.status();
            String key = s.currentFloor() + "/" + s.doorState() + "/" + s.direction();
            if (!key.equals(lastSent.put(s.elevatorId(), key))) {
                pusher.submit(() -> http.post(eventsUrl, s, StatusOnlyResponse.class));
            }
        }
    }

    private boolean validFloor(int floor) {
        return floor >= -5 && floor < totalFloors; // επιτρέπονται έως 5 υπόγεια
    }

    /** Απλός αλγόριθμος αναφοράς: ο ανελκυστήρας με το μικρότερο (στάσεις σε αναμονή × 2 + απόσταση). */
    synchronized String dispatch(int source, int destination) {
        SimElevator best = elevators.values().stream()
                .min(Comparator.comparingInt(e -> e.pendingStops() * 2 + Math.abs(e.floor() - source)))
                .orElseThrow();
        Ride ride = new Ride(best.id(), source, destination, elapsedMs());
        if (best.doorsOpenAt(source)) {
            // Ο ανελκυστήρας είναι ήδη εδώ με ανοιχτές πόρτες: ο επιβάτης μπαίνει αμέσως.
            // (Ίδιος ορισμός με το TS, που μετράει επιβίβαση όταν βλέπει ανοιχτές πόρτες στον όροφο αφετηρίας.)
            ride.t1 = ride.t0;
            if (source == destination) {
                ride.t2 = ride.t0;
            }
        } else {
            best.addStop(source);
        }
        best.addStop(destination);
        rides.add(ride);
        return best.id();
    }

    synchronized void onDoorsOpen(String elevatorId, int floor, long timeMs) {
        for (Ride ride : rides) {
            if (!ride.elevator.equals(elevatorId)) {
                continue;
            }
            if (ride.t1 == null && floor == ride.source) {
                ride.t1 = timeMs;
                if (ride.source == ride.destination) {
                    ride.t2 = timeMs;
                }
            } else if (ride.t1 != null && ride.t2 == null && floor == ride.destination && timeMs > ride.t1) {
                ride.t2 = timeMs;
            }
        }
    }

    synchronized CentralMetrics metrics() {
        long waitSum = 0, maxWait = 0, journeySum = 0;
        int boarded = 0, arrived = 0;
        for (Ride ride : rides) {
            if (ride.t1 != null) {
                long wait = ride.t1 - ride.t0;
                waitSum += wait;
                maxWait = Math.max(maxWait, wait);
                boarded++;
            }
            if (ride.t2 != null) {
                journeySum += ride.t2 - ride.t0;
                arrived++;
            }
        }
        return new CentralMetrics(
                (int) Math.round(boarded == 0 ? 0 : waitSum / 1000.0 / boarded),
                (int) Math.round(arrived == 0 ? 0 : journeySum / 1000.0 / arrived),
                (int) Math.round(maxWait / 1000.0),
                0);
    }

    private synchronized SimElevator elevator(String id) {
        return elevators.get(id);
    }

    // ---------------- HTTP ----------------

    private void handleCentral(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            if (path.equals("/api/v1/central/status") && method.equals("GET")) {
                reply(ex, 200, Map.of("status", "OPERATIONAL", "timestamp", (int) (elapsedMs() / 1000)));
            } else if (path.equals("/api/v1/central/metrics") && method.equals("GET")) {
                reply(ex, 200, metrics());
            } else if (path.equals("/api/v1/central/config") && method.equals("PUT")) {
                JsonNode body = JSON.readTree(ex.getRequestBody());
                if (!body.path("totalElevators").isInt() || !body.path("totalFloors").isInt()) {
                    reply(ex, 400, Map.of("status", 400));
                    return;
                }
                int n = body.get("totalElevators").asInt();
                int floors = body.get("totalFloors").asInt();
                if (n < 1 || n > 20 || floors < 2 || floors > 200) { // id από A έως T
                    reply(ex, 400, Map.of("status", 400));
                    return;
                }
                configure(n, floors);
                reply(ex, 200, Map.of("status", 200));
            } else if (path.equals("/api/v1/central/requests") && method.equals("POST")) {
                JsonNode body = JSON.readTree(ex.getRequestBody());
                if (!body.path("sourceFloor").isInt() || !body.path("destinationFloor").isInt()) {
                    reply(ex, 400, Map.of("status", 400));
                    return;
                }
                int from = body.get("sourceFloor").asInt();
                int to = body.get("destinationFloor").asInt();
                if (!validFloor(from) || !validFloor(to)) {
                    reply(ex, 400, Map.of("status", 400));
                    return;
                }
                reply(ex, 200, Map.of("status", 200, "assignedElevator", dispatch(from, to)));
            } else {
                reply(ex, 404, Map.of("status", 404));
            }
        } catch (IOException e) { // χαλασμένο JSON
            reply(ex, 400, Map.of("status", 400));
        }
    }

    private void handleElevator(HttpExchange ex) throws IOException {
        // /api/v1/elevators/{id}/status  ή  /api/v1/elevators/{id}/stops
        String[] parts = ex.getRequestURI().getPath().split("/");
        SimElevator e = parts.length == 6 ? elevator(parts[4]) : null;
        if (e == null) {
            reply(ex, 404, Map.of("status", 404));
            return;
        }
        String action = parts[5];
        try {
            if (action.equals("status") && ex.getRequestMethod().equals("GET")) {
                reply(ex, 200, e.status());
            } else if (action.equals("stops") && ex.getRequestMethod().equals("POST")) {
                JsonNode body = JSON.readTree(ex.getRequestBody());
                if (!body.path("sourceFloor").isInt() || !body.path("destinationFloor").isInt()
                        || !validFloor(body.get("sourceFloor").asInt())
                        || !validFloor(body.get("destinationFloor").asInt())) {
                    reply(ex, 400, Map.of("status", 400));
                    return;
                }
                e.addStop(body.get("sourceFloor").asInt());      // πρώτα παίρνει τον επιβάτη
                e.addStop(body.get("destinationFloor").asInt()); // μετά τον αφήνει
                reply(ex, 200, Map.of("status", 200));
            } else {
                reply(ex, 404, Map.of("status", 404));
            }
        } catch (IOException err) {
            reply(ex, 400, Map.of("status", 400));
        }
    }

    private static void reply(HttpExchange ex, int code, Object body) throws IOException {
        byte[] bytes = JSON.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Override
    public synchronized void close() {
        if (ticker != null) {
            ticker.shutdownNow();
        }
        server.stop(0);
        httpThreads.shutdownNow();
        pusher.shutdownNow();
    }

    /**
     * Εκκίνηση από τη γραμμή εντολών, π.χ.:
     *   java -cp target/evaluation-system.jar evaluation.reference.ReferenceSystem --port 8080
     *   (προαιρετικά: --floor-ms 1000 --door-ms 2000 --ts http://127.0.0.1:9000)
     */
    public static void main(String[] args) throws Exception {
        Map<String, String> opt = new LinkedHashMap<>();
        for (int i = 0; i + 1 < args.length; i += 2) {
            opt.put(args[i].replaceFirst("^--", ""), args[i + 1]);
        }
        int port = Integer.parseInt(opt.getOrDefault("port", "8080"));
        long floorMs = Long.parseLong(opt.getOrDefault("floor-ms", "1000"));
        long doorMs = Long.parseLong(opt.getOrDefault("door-ms", "2000"));
        String ts = opt.get("ts"); // π.χ. --ts http://127.0.0.1:9000
        ReferenceSystem system = new ReferenceSystem(port, floorMs, doorMs, ts);
        System.out.println("Σύστημα αναφοράς στο " + system.url()
                + " (1 όροφος = " + floorMs + " ms, πόρτες = " + doorMs + " ms)");
        if (ts != null) {
            System.out.println("Γεγονότα ανελκυστήρων → " + ts + EventServer.PATH);
        }
        System.out.println("Ανελκυστήρες: A=" + system.url() + ",B=" + system.url() + ",... (όλοι στο ίδιο port)");
        Thread.currentThread().join(); // τρέχει μέχρι Ctrl+C
    }
}

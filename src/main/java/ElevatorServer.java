import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class ElevatorServer {
    private final int port;
    private final Elevator elevator;
    private final String elevatorId;
    private HttpServer server;

    public ElevatorServer(Elevator elevator, int port, char idChar) {
        this.port = port;
        this.elevator = elevator;
        this.elevatorId = String.valueOf(idChar).toLowerCase();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        
        String contextPath = "/api/v1/elevators/" + elevatorId + "/stops";

        HttpHandler commandHandler = new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String method = exchange.getRequestMethod();
                String responseBody = "";
                int statusCode = 200;

                if ("GET".equalsIgnoreCase(method)) {
                    // GET: Επιστρέφει το status του ανελκυστήρα σε μορφή JSON
                    responseBody = String.format(
                        "{\n  \"elevatorId\": \"%s\",\n  \"currentFloor\": %d,\n  \"status\": \"%s\"\n}",
                        elevatorId,
                        elevator.getFloor(),
                        elevator.getStatus()
                    );
                    statusCode = 200;

                } else if ("POST".equalsIgnoreCase(method)) {
                    // POST: Διαβάζει το JSON body και προσθέτει τον στόχο
                    String requestBody = new String(
                        exchange.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8
                    );

                    try {
                        // Εξαγωγή του ορόφου μέσω της ξεχωριστής μεθόδου
                        int targetFloor = extractFloorFromJson(requestBody);
                        
                        // Εκτέλεση της εντολής στον ανελκυστήρα 
                        // (Αν η μέθοδος σου λέγεται setTargetFloor ή addStop, άλλαξέ το ανάλογα)
                        elevator.setTargetFloor(targetFloor); 

                        responseBody = String.format(
                            "{\n  \"status\": \"SUCCESS\",\n  \"message\": \"Target floor %d added successfully\"\n}",
                            targetFloor
                        );
                        statusCode = 201; // Created
                    } catch (Exception e) {
                        responseBody = "{\n  \"status\": \"ERROR\",\n  \"message\": \"Invalid JSON or targetFloor format\"\n}";
                        statusCode = 400; // Bad Request
                    }

                } else {
                    responseBody = "{\n  \"error\": \"Method Not Allowed\"\n}";
                    statusCode = 405;
                }

                byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);

                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(statusCode, response.length);

                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response);
                }
            }
        };

        server.createContext(contextPath, commandHandler);
        server.setExecutor(null); 
        server.start();
        
        System.out.println("ElevatorServer [" + elevatorId + "] is listening on port " + port + 
                           " at endpoint http://localhost:" + port + contextPath);
    }

    /**
     * Βοηθητική μέθοδος για την εξαγωγή του targetFloor από το JSON string 
     * χωρίς τη χρήση βαριών εξωτερικών βιβλιοθηκών.
     */
    private int extractFloorFromJson(String json) {
        // Καθαρισμός κενών χαρακτήρων
        String cleaned = json.replaceAll("\\s+", "");
        
        // Αναζήτηση του κλειδιού "targetFloor"
        String key = "\"targetFloor\":";
        int keyIndex = cleaned.indexOf(key);
        
        if (keyIndex == -1) {
            throw new IllegalArgumentException("Key 'targetFloor' not found in JSON");
        }
        
        int startIndex = keyIndex + key.length();
        int endIndex = startIndex;
        
        // Εντοπισμός του τέλους της τιμής (μέχρι κόμμα ή κλειστό άγκιστρο)
        while (endIndex < cleaned.length() && 
               Character.isDigit(cleaned.charAt(endIndex))) {
            endIndex++;
        }
        
        String floorStr = cleaned.substring(startIndex, endIndex);
        return Integer.parseInt(floorStr);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            System.out.println("ElevatorServer [" + elevatorId + "] stopped.");
        }
    }
}
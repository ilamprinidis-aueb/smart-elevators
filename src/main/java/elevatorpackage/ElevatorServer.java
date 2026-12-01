package elevatorpackage;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.ObjectMapper;

public class ElevatorServer {
    private final int port;
    private final Elevator elevator;
    private final String elevatorId;
    private HttpServer server;

    // Incoming JSON request
    public record ElevatorRequest(int sourceFloor, int destinationFloor) {}

    // Outgoing JSON response for GET /status
    public record ElevatorStatusResponse(
        String elevatorId,
        String operatingState,
        int currentFloor,
        String direction,
        String doorState
    ) {}

    // Inside your server setup method:
    ObjectMapper mapper = new ObjectMapper(); // Reuse one instance across requests (thread-safe)

    public ElevatorServer(Elevator elevator, int port, char idChar) {
        this.port = port;
        this.elevator = elevator;
        this.elevatorId = String.valueOf(idChar).toLowerCase();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        
        String basePath = "/api/v1/elevators/" + elevatorId;
        String statusPath = basePath + "/status";
        String stopsPath = basePath + "/stops";

        HttpHandler commandHandler = new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String path = exchange.getRequestURI().getPath();
                String method = exchange.getRequestMethod();
                String responseBody = "";
                int statusCode = 200;

                if ("GET".equalsIgnoreCase(method) && path.endsWith("/status")) {
                    // GET: Returns the elevator status in JSON format
                    ElevatorStatusResponse statusResponse = new ElevatorStatusResponse(
                        elevatorId,
                        elevator.getOperatingState().name(),
                        elevator.getFloor(),
                        elevator.getDirection().name(),
                        elevator.getDoorStatus().name()
                    );
                    responseBody = mapper.writerWithDefaultPrettyPrinter()
                                       .writeValueAsString(statusResponse);
                    statusCode = 200;

                } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/stops")) {
                    // POST: Reads the JSON body and adds the target
                    try (InputStream is = exchange.getRequestBody()) {
                        ElevatorRequest request = mapper.readValue(is, ElevatorRequest.class);
                        elevator.addTargetFloor(request.sourceFloor(), request.destinationFloor());

                        statusCode = 200;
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
                } else {
                    statusCode = 405;
                    responseBody = mapper.writeValueAsString(statusCode);
                    System.err.println("Method Not Allowed");
                }

                byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);

                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(statusCode, response.length);

                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response);
                }
            }
        };

        server.createContext(basePath, commandHandler);
        server.setExecutor(null); 
        server.start();
        
        System.out.println("ElevatorServer [" + elevatorId + "] is listening on port " + port);
        System.out.println(" -> GET  status: http://localhost:" + port + statusPath);
        System.out.println(" -> POST stops:  http://localhost:" + port + stopsPath);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            System.out.println("ElevatorServer [" + elevatorId + "] stopped.");
        }
    }
}
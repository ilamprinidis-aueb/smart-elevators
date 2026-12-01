package centralelements;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;


public class DispatchServer {
    private final int port;
    private HttpServer server;

    // This dispatch server communicatew with the elevators through this client

    private DispatchAlgorithm dispatchAlgorithm;
    public void setDispatchAlgorithm(DispatchAlgorithm a) {
        dispatchAlgorithm=a;
    }

    // Incoming JSON request
    public record ElevatorRequest(int sourceFloor, int destinationFloor) {}
    // Incoming JSON request for register (only elevatorId for now)
    public record RegisterRequest(String elevatorId) {}
    // Outgoing JSON response
    public record ElevatorResponse(int status, String assignedElevator) {}

    // Inside your server setup method:
    ObjectMapper mapper = new ObjectMapper(); // Reuse one instance across requests (thread-safe)

    public DispatchServer(int port) {
        System.out.println("Dispatch server deployed!");
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        
        String basePath = "/api/v1/central";
        String contextPath = basePath + "/requests";
        String elevatorsPath = basePath + "/elevators";

        HttpHandler commandHandler = new HttpHandler() {
            @Override 
            public void handle(HttpExchange exchange) throws IOException {
                String method = exchange.getRequestMethod();
                String path = exchange.getRequestURI().getPath();
                String responseBody = "";
                int statusCode = 200;

                if ("POST".equalsIgnoreCase(method) && path.equals(contextPath)) {
                    try (InputStream is = exchange.getRequestBody()) {
                        statusCode = 200;
                        // Unpack the incoming JSON stream into your Java object
                        ElevatorRequest request = mapper.readValue(is, ElevatorRequest.class);

                        String elevatorId = dispatchAlgorithm.addRequest(request.sourceFloor, request.destinationFloor);
                        
                        ElevatorResponse resObj = new ElevatorResponse(200, elevatorId);
                        responseBody = mapper.writeValueAsString(resObj);
                    } catch (IOException e) { 
                        // Triggers if the client sends malformed JSON or missing/wrong-type fields
                        statusCode = 400;
                        responseBody = mapper.writeValueAsString(new ElevatorResponse(400, "none"));
                        System.err.println("Invalid JSON payload: " + e.getMessage());
                    } catch (InterruptedException e){ //TODO 
                        statusCode = 400;
                        responseBody = mapper.writeValueAsString(new ElevatorResponse(400, "none"));
                        System.err.println("Elevator server was interrupted, please try again.");
                    }
                } else if ("POST".equalsIgnoreCase(method) && path.equals(elevatorsPath + "/register")) {
                    try (InputStream is = exchange.getRequestBody()) {
                        RegisterRequest req = mapper.readValue(is, RegisterRequest.class);
                        if (req.elevatorId() == null || req.elevatorId().isBlank()) {
                            statusCode = 400;
                            responseBody = mapper.writeValueAsString(new ElevatorResponse(400, "none"));
                        } else {
                            System.out.println("Registered elevator: " + req.elevatorId());
                            dispatchAlgorithm.registerElevator(req.elevatorId);
                            statusCode = 200;
                            responseBody = mapper.writeValueAsString(new ElevatorResponse(200, req.elevatorId()));
                        }
                    } catch (IOException e) {
                        statusCode = 400;
                        responseBody = mapper.writeValueAsString(new ElevatorResponse(400, "none"));
                        System.err.println("Invalid register JSON payload: " + e.getMessage());
                    }
                } else if ("DELETE".equalsIgnoreCase(method) && path.startsWith(elevatorsPath + "/")) {
                    String elevatorId = path.substring((elevatorsPath + "/").length());
                    if (elevatorId.isBlank() || elevatorId.equals("register")) {
                        statusCode = 400;
                        responseBody = mapper.writeValueAsString(new ElevatorResponse(400, "none"));
                    } else {
                        System.out.println("Unregistered elevator: " + elevatorId);
                        dispatchAlgorithm.unregisterElevator(elevatorId);
                        statusCode = 200;
                        responseBody = mapper.writeValueAsString(new ElevatorResponse(200, elevatorId));
                    }
                } else {
                    statusCode = 400;
                    responseBody = mapper.writeValueAsString(new ElevatorResponse(400, "none"));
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
        server.setExecutor(null); //default Executor
        server.start();
        
        System.out.println("DispatchServer is listening on port " + port + 
                           " at endpoint http://localhost:" + port + contextPath);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            System.out.println("Dispatch Server stopped.");
        }
    }
}
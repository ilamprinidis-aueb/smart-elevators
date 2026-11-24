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
        
        String contextPath = "/api/v1/central/requests";

        HttpHandler commandHandler = new HttpHandler() {
            @Override 
            public void handle(HttpExchange exchange) throws IOException {
                String method = exchange.getRequestMethod();
                String responseBody = "";
                int statusCode = 200;
                if ("POST".equalsIgnoreCase(method)) {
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
                        System.out.println("Invalid JSON payload: " + e.getMessage());
                    } catch (InterruptedException e){ //TODO 
                        statusCode = 400;
                        responseBody = mapper.writeValueAsString(new ElevatorResponse(400, "none"));
                        System.err.println("Elevator server was interrupted, please try again.");
                    }
                } else {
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

        server.createContext(contextPath, commandHandler);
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
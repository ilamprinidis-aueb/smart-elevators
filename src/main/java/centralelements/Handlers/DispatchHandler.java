// https://claude.ai/share/2c525902-2b9a-4d46-98e6-6d671b656674
package centralelements.Handlers;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import centralelements.DispatchAlgorithm;


public class DispatchHandler implements HttpHandler  {
    DispatchAlgorithm dispatchAlgorithm;
    public DispatchHandler(DispatchAlgorithm dispatchAlgorithm) {
        this.dispatchAlgorithm = dispatchAlgorithm;
    }
    
    ObjectMapper mapper = new ObjectMapper(); // Reuse one instance across requests (thread-safe)

    String requestPath = "/api/v1/central/requests";

    // Incoming JSON request
    public record ElevatorRequest(int sourceFloor, int destinationFloor) {}
    // Outgoing JSON response
    public record ElevatorResponse(int status, String assignedElevator) {}
    
    
    @Override 
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String responseBody = "";
        int statusCode = 200;

        if ("POST".equalsIgnoreCase(method) && path.equals(requestPath)) {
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
        } else {
            System.err.print("Dispatch handler got handled a non-dispatch request.");
        }

        byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, response.length);

        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }
}


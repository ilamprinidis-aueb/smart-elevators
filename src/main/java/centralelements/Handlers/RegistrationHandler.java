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


public class RegistrationHandler implements HttpHandler  {
    DispatchAlgorithm dispatchAlgorithm;
    public RegistrationHandler(DispatchAlgorithm dispatchAlgorithm) {
        this.dispatchAlgorithm = dispatchAlgorithm;
    }
    
    ObjectMapper mapper = new ObjectMapper(); // Reuse one instance across requests (thread-safe)

    String registrationPath = "/api/v1/central/elevators/register";
    String removalPath = "/api/v1/central/elevators/"; //+id of the elevator

    public record RegisterRequest(String elevatorId) {}
    private record RegisterResponse(int status) {}

    @Override 
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String responseBody = "";
        int statusCode = 200;

        if ("POST".equalsIgnoreCase(method) && path.equals(registrationPath)) {
            try (InputStream is = exchange.getRequestBody()) {
                RegisterRequest req = mapper.readValue(is, RegisterRequest.class);
                if (req.elevatorId() == null || req.elevatorId().isBlank()) {
                    statusCode = 400;
                    responseBody = mapper.writeValueAsString(new RegisterResponse(400));
                } else {
                    System.out.println("Registered elevator: " + req.elevatorId());
                    dispatchAlgorithm.registerElevator(req.elevatorId);
                    statusCode = 200;
                    responseBody = mapper.writeValueAsString(new RegisterResponse(200));
                }
            } catch (IOException e) {
                statusCode = 400;
                responseBody = mapper.writeValueAsString(new RegisterResponse(400));
                System.err.println("Invalid register JSON payload: " + e.getMessage());
            }
        } else if ("DELETE".equalsIgnoreCase(method) && path.startsWith(removalPath + "/")) {
            String elevatorId = path.substring((removalPath + "/").length());
            if (elevatorId.isBlank() || elevatorId.equals("register")) {
                statusCode = 400;
                responseBody = mapper.writeValueAsString(new RegisterResponse(400));
            } else {
                System.out.println("Unregistered elevator: " + elevatorId);
                dispatchAlgorithm.unregisterElevator(elevatorId);
                statusCode = 200;
                responseBody = mapper.writeValueAsString(new RegisterResponse(200));
            }
        } else {
            System.err.print("Registration handler got handled a non-dispatch request.");
        }

        byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, response.length);

        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }
}


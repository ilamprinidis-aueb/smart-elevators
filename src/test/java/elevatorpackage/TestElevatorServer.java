package elevatorpackage;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

public class TestElevatorServer {
    private Elevator elevator;
    private ElevatorServer server;
    private HttpClient client;
    private ObjectMapper mapper;

    private static final String ELEVATOR_ID="A";
    private static final int TEST_SERVER_PORT = 8091;
    private static final String BASE_URL = "http://localhost:" 
                                        + TEST_SERVER_PORT 
                                        + "/api/v1/elevators/" 
                                        + ELEVATOR_ID;

    @Before
    public void setup() throws Exception {
        // Reset static values and start an elevator + server on separate ports
        Elevator.oneSecond = 50;
        elevator = new Elevator(1.7, 2.0, 2.4, 2.0, ELEVATOR_ID);

        server = new ElevatorServer(elevator, TEST_SERVER_PORT, "A");
        server.start();

        client = HttpClient.newHttpClient();
        mapper = new ObjectMapper();
    }

    @After
    public void tearDown() {
        // Stop both the test server and the elevator to free the ports
        if (server != null) {server.stop();}
        if (elevator != null) {elevator.stop();}
        Elevator.oneSecond = 1000;
    }

    @Test
    public void testGetStatus() throws Exception {
        // Send GET request to /status and check the returned JSON fields
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/status"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        Assert.assertEquals("failure - expected HTTP 200", 200, response.statusCode());

        ElevatorServer.ElevatorStatusResponse status =
                mapper.readValue(response.body(), ElevatorServer.ElevatorStatusResponse.class);

        Assert.assertEquals("failure - wrong elevator ID", ELEVATOR_ID, status.elevatorId());
        Assert.assertEquals("failure - wrong operating state", "NORMAL", status.operatingState());
        Assert.assertEquals("failure - wrong starting floor", 0, status.currentFloor());
        Assert.assertEquals("failure - wrong starting direction", "IDLE", status.direction());
        Assert.assertEquals("failure - wrong starting door state", "CLOSE", status.doorState());
    }

    @Test
    public void testPostValidStop() throws Exception {
        // Send a valid POST request to /stops with source and destination floors
        String jsonBody = "{\"sourceFloor\": 0, \"destinationFloor\": 2}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/stops"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        Assert.assertEquals("failure - expected HTTP 200 for valid stop", 200, response.statusCode());
        Assert.assertEquals("failure - expected body 200", "200", response.body());
    }

    @Test
    public void testPostInvalidJsonReturns400() throws Exception {
        // Send broken JSON to make sure the server responds with 400 Bad Request
        String invalidJson = "{invalid json payload}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/stops"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(invalidJson))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        Assert.assertEquals("failure - expected HTTP 400 for invalid JSON", 400, response.statusCode());
        Assert.assertEquals("failure - expected body 400", "400", response.body());
    }

    @Test
    public void testMethodNotAllowedReturns405() throws Exception {
        // Send an unsupported HTTP method (DELETE) to check 405 response
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/status"))
                .DELETE()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        Assert.assertEquals("failure - expected HTTP 405 for unsupported method", 405, response.statusCode());
        Assert.assertEquals("failure - expected body 405", "405", response.body());
    }
}
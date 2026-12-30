package centralelements;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import centralelements.Algorithms.DefaultDispatch;
import centralelements.Handlers.DispatchHandler;

public class TestDispatchServer {
    private CentralServer server;
    private HttpClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    private static final int TEST_PORT = 8086;
    private static final int MIN_FLOOR = 0;
    private static final int MAX_FLOOR = 10;
    private static final String BASE_URL = "http://localhost:" + TEST_PORT;
    private static final String ENDPOINT = BASE_URL + "/api/v1/central/requests";
    private final String validJson = "{\"sourceFloor\":1,\"destinationFloor\":5}";

    // A fresh server is started, an elevator is registered, and the HTTP client is created
    @Before
    public void setup() throws IOException {
        DispatchAlgorithm dispatchAlgorithm = new DefaultDispatch();
        dispatchAlgorithm.registerElevator("A");
        server = new CentralServer(TEST_PORT, MIN_FLOOR, MAX_FLOOR);
        server.setDispatchAlgorithm(dispatchAlgorithm);
        server.start();
        client = HttpClient.newHttpClient();
    }

    // The server is stopped after every test so that the port is free for the next one
    @After
    public void tearDown() {
        server.stop();
    }

    // Helper method that sends a request and returns the response
    private HttpResponse<String> send(String method, String url, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder().uri(URI.create(url));
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    // Normal work: a valid json returns status 200 and an assigned elevator
    @Test
    public void testValidPostRequest() throws Exception {
        HttpResponse<String> response = send("POST", ENDPOINT, validJson);
        Assert.assertEquals("failure - wrong http status", 200, response.statusCode());
        DispatchHandler.ElevatorResponse res =
                mapper.readValue(response.body(), DispatchHandler.ElevatorResponse.class);
        Assert.assertEquals("failure - wrong status in body", 200, res.status());
        Assert.assertNotNull("failure - elevator should be assigned", res.assignedElevator());
    }

    // The response must be json encoded in utf-8
    @Test
    public void testResponseContentType() throws Exception {
        HttpResponse<String> response = send("POST", ENDPOINT, validJson);
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        Assert.assertEquals("failure - wrong content type", "application/json; charset=UTF-8", contentType);
    }

    // Two requests in a row, the server must keep working after the first one
    @Test
    public void testMultipleRequests() throws Exception {
        HttpResponse<String> first = send("POST", ENDPOINT, validJson);
        HttpResponse<String> second = send("POST", ENDPOINT, "{\"sourceFloor\":3,\"destinationFloor\":0}");
        Assert.assertEquals("failure - first request failed", 200, first.statusCode());
        Assert.assertEquals("failure - second request failed", 200, second.statusCode());
    }

    // The next three tests check that status 400 is returned for malformed json, empty body and wrong field type
    @Test
    public void testMalformedJson() throws Exception {
        HttpResponse<String> response = send("POST", ENDPOINT, "{this is not json");
        Assert.assertEquals("failure - malformed json should give 400", 400, response.statusCode());
        DispatchHandler.ElevatorResponse res =
                mapper.readValue(response.body(), DispatchHandler.ElevatorResponse.class);
        Assert.assertEquals("failure - wrong status in body", 400, res.status());
        Assert.assertNull("failure - elevator should be null", res.assignedElevator());
    }

    @Test
    public void testEmptyBody() throws Exception {
        HttpResponse<String> response = send("POST", ENDPOINT, "");
        Assert.assertEquals("failure - empty body should give 400", 400, response.statusCode());
    }

    @Test
    public void testWrongFieldType() throws Exception {
        HttpResponse<String> response = send("POST", ENDPOINT, "{\"sourceFloor\":\"abc\",\"destinationFloor\":5}");
        Assert.assertEquals("failure - wrong field type should give 400", 400, response.statusCode());
    }

    // Only POST is accepted, so a GET returns status 405
    @Test
    public void testGetMethodNotAllowed() throws Exception {
        HttpResponse<String> response = send("GET", ENDPOINT, null);
        Assert.assertEquals("failure - GET should give HTTP 405", 405, response.statusCode());
        DispatchHandler.ElevatorResponse res =
                mapper.readValue(response.body(), DispatchHandler.ElevatorResponse.class);
        Assert.assertEquals("failure - GET should give status 405 in body", 405, res.status());
        Assert.assertNull("failure - elevator should be null", res.assignedElevator());
    }

    // A path that does not exist is not handled by the server context
    @Test
    public void testUnknownEndpoint() throws Exception {
        HttpResponse<String> response = send("POST", BASE_URL + "/api/v1/unknown", validJson);
        Assert.assertEquals("failure - unknown path should give 404", 404, response.statusCode());
    }

    // After stop the server must refuse connections
    @Test(expected = IOException.class)
    public void testServerStopped() throws Exception {
        server.stop();
        send("POST", ENDPOINT, validJson);
    }
}

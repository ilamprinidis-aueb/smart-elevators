package ui.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import ui.model.StatusResponseDto;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class TestFloorUiServer {
    private static final int TEST_FLOOR = 2;
    private static final int TEST_PORT = 9101;
    private static final String BASE_URL = "http://localhost:" + TEST_PORT;
    private static final String ENDPOINT = BASE_URL + "/api/v1/ui/" + TEST_FLOOR + "/message";

    private FloorUiServer server;
    private HttpClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    @Before
    public void setup() throws IOException {
        server = new FloorUiServer(TEST_FLOOR, TEST_PORT);
        server.start();
        client = HttpClient.newHttpClient();
    }

    @After
    public void tearDown() {
        server.stop();
    }

    private HttpResponse<String> send(String method, String url, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json; charset=UTF-8");

        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    public void testValidAlertMessage() throws Exception {
        HttpResponse<String> response = send("POST", ENDPOINT, "{\"message\":\"Elevator B out of service\"}");
        StatusResponseDto body = mapper.readValue(response.body(), StatusResponseDto.class);

        Assert.assertEquals(200, response.statusCode());
        Assert.assertEquals(200, body.status());
        Assert.assertEquals("Elevator B out of service", server.getActiveMessage());
    }

    @Test
    public void testNullMessageResetsState() throws Exception {
        send("POST", ENDPOINT, "{\"message\":\"Emergency\"}");
        HttpResponse<String> response = send("POST", ENDPOINT, "{\"message\":null}");
        StatusResponseDto body = mapper.readValue(response.body(), StatusResponseDto.class);

        Assert.assertEquals(200, response.statusCode());
        Assert.assertEquals(200, body.status());
        Assert.assertNull(server.getActiveMessage());
    }

    @Test
    public void testMalformedJsonReturns400() throws Exception {
        HttpResponse<String> response = send("POST", ENDPOINT, "{invalid json");
        StatusResponseDto body = mapper.readValue(response.body(), StatusResponseDto.class);

        Assert.assertEquals(400, response.statusCode());
        Assert.assertEquals(400, body.status());
    }

    @Test
    public void testGetMethodReturns405() throws Exception {
        HttpResponse<String> response = send("GET", ENDPOINT, null);
        StatusResponseDto body = mapper.readValue(response.body(), StatusResponseDto.class);

        Assert.assertEquals(405, response.statusCode());
        Assert.assertEquals(405, body.status());
    }

    @Test
    public void testUnknownPathReturns404() throws Exception {
        HttpResponse<String> response = send("POST", BASE_URL + "/api/v1/ui/99/message", "{\"message\":\"Hi\"}");
        Assert.assertEquals(404, response.statusCode());
    }

    @Test(expected = IOException.class)
    public void testStoppedServerRefusesConnections() throws Exception {
        server.stop();
        send("POST", ENDPOINT, "{\"message\":\"Test\"}");
    }
}
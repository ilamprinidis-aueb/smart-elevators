package ui.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import ui.model.RideResponseDto;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class TestCentralClient {
    private static final int MOCK_PORT = 9102;
    private static final String MOCK_URL = "http://localhost:" + MOCK_PORT;

    private HttpServer mockServer;
    private CentralClient centralClient;
    private int mockStatusCode;
    private String mockResponseBody;

    @Before
    public void setup() throws IOException {
        mockStatusCode = 200;
        mockResponseBody = "{\"status\":200,\"assignedElevator\":\"A\"}";

        mockServer = HttpServer.create(new InetSocketAddress(MOCK_PORT), 0);
        mockServer.createContext("/api/v1/central/requests", exchange -> {
            byte[] responseBytes = mockResponseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(mockStatusCode, responseBytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(responseBytes);
            }
        });
        mockServer.setExecutor(null);
        mockServer.start();

        centralClient = new CentralClient(MOCK_URL);
    }

    @After
    public void tearDown() {
        if (mockServer != null) {
            mockServer.stop(0);
        }
    }

    @Test
    public void testSendRideRequestSuccess() throws Exception {
        RideResponseDto response = centralClient.sendRideRequest(1, 5);

        Assert.assertEquals(200, response.status());
        Assert.assertEquals("A", response.assignedElevator());
    }

    @Test(expected = RuntimeException.class)
    public void testSendRideRequestThrowsOn400() throws Exception {
        mockStatusCode = 400;
        mockResponseBody = "{\"status\":400,\"assignedElevator\":\"none\"}";

        centralClient.sendRideRequest(1, 999);
    }

    @Test(expected = IOException.class)
    public void testSendRideRequestThrowsWhenServerDown() throws Exception {
        mockServer.stop(0);
        centralClient.sendRideRequest(0, 3);
    }
}
package centralelements;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import org.junit.Assert;
import org.junit.Test;

public class TestUiClient {

    @Test
    public void testUiRequestRecord() {
        // Checks that UiRequest stores the message correctly
        UiClient.UiRequest req = new UiClient.UiRequest("Hello UI");
        Assert.assertEquals("Hello UI", req.message());
    }

    @Test
    public void testSendRequestSucceeds() throws IOException, InterruptedException {
        // Start a test server for floor 1 (port 9001)
        HttpServer server = HttpServer.create(new InetSocketAddress(9001), 0);
        try {
            server.createContext("/api/v1/ui/1/message", exchange -> {
                byte[] response = "OK".getBytes();
                exchange.sendResponseHeaders(200, response.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response);
                }
            });
            server.start();

            // Send the message
            UiClient client = new UiClient();
            client.sendRequest("Elevator A arriving", 1);
        } finally {
            // Stop the server even if an error occurs
            server.stop(0);
        }
    }

    @Test
    public void testSendRequestWhenServerIsDown() throws InterruptedException {
        // Send to a floor with no running server (port 9099)
        UiClient client = new UiClient();
        client.sendRequest("Test message", 99);
    }
}

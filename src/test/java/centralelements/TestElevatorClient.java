package centralelements;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import org.junit.Assert;
import org.junit.Test;

public class TestElevatorClient {

    @Test
    public void testElevatorRequestRecord() {
        // Checks that ElevatorRequest stores the floors correctly
        ElevatorClient.ElevatorRequest req = new ElevatorClient.ElevatorRequest(1, 5);
        Assert.assertEquals(1, req.sourceFloor());
        Assert.assertEquals(5, req.destinationFloor());
    }

    @Test
    public void testSendRequestInvalidIdReturnsFalse() throws InterruptedException {
        // Elevator ID with more than 1 letter should return false
        ElevatorClient client = new ElevatorClient();
        boolean result = client.sendRequest("AB", 1, 5);
        Assert.assertFalse(result);
    }

    @Test
    public void testSendRequestReturnsTrueWhenServerResponds200() throws IOException, InterruptedException {
        // Start a test server for elevator A (port 8081)
        HttpServer server = HttpServer.create(new InetSocketAddress(8081), 0);
        try {
            server.createContext("/api/v1/elevators/A/stops", exchange -> {
                byte[] response = "OK".getBytes();
                exchange.sendResponseHeaders(200, response.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response);
                }
            });
            server.start();

            ElevatorClient client = new ElevatorClient();
            boolean result = client.sendRequest("A", 0, 5);
            Assert.assertTrue(result);
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void testIsAliveReturnsTrueWhenServerResponds200() throws IOException {
        // Start a test server for elevator A (port 8081)
        HttpServer server = HttpServer.create(new InetSocketAddress(8081), 0);
        try {
            server.createContext("/api/v1/elevators/A/status", exchange -> {
                byte[] response = "UP".getBytes();
                exchange.sendResponseHeaders(200, response.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response);
                }
            });
            server.start();

            ElevatorClient client = new ElevatorClient();
            Assert.assertTrue(client.isAlive("A"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void testIsAliveReturnsFalseWhenServerIsDown() {
        // Elevator Z (port 8106) has no running server
        ElevatorClient client = new ElevatorClient();
        Assert.assertFalse(client.isAlive("Z"));
    }

    @Test
    public void testCheckRequestCostReturnsValue() throws IOException, InterruptedException {
        // Start a test server for elevator A (port 8081) returning cost "42"
        HttpServer server = HttpServer.create(new InetSocketAddress(8081), 0);
        try {
            server.createContext("/api/v1/elevators/A/checkrequestcost", exchange -> {
                byte[] response = "42".getBytes();
                exchange.sendResponseHeaders(200, response.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response);
                }
            });
            server.start();

            ElevatorClient client = new ElevatorClient();
            long cost = client.checkRequestCost("A", 1, 5);
            Assert.assertEquals(42L, cost);
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void testCheckRequestCostInvalidIdReturnsMaxValue() throws InterruptedException {
        // Elevator ID with more than 1 letter should return Long.MAX_VALUE
        ElevatorClient client = new ElevatorClient();
        long cost = client.checkRequestCost("AB", 1, 5);
        Assert.assertEquals(Long.MAX_VALUE, cost);
    }
}

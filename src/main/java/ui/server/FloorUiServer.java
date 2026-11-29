package ui.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;

public class FloorUiServer {
    private final int port;
    private final int floor;
    private final ObjectMapper objectMapper;
    private HttpServer server;
    private volatile String activeMessage;

    public FloorUiServer(int floor, int port) {
        this.floor = floor;
        this.port = port;
        this.objectMapper = new ObjectMapper();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(null);
        server.start();
        System.out.println("FloorUiServer for floor " + floor + " listening on port " + port);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            System.out.println("FloorUiServer for floor " + floor + " stopped.");
        }
    }

    public String getActiveMessage() {
        return activeMessage;
    }
}
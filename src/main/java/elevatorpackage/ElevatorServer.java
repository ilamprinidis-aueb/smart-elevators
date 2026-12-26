package elevatorpackage;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import elevatorpackage.Handlers.ElevatorHandler;
import java.io.IOException;
import java.net.InetSocketAddress;

public class ElevatorServer {
  private final int port;
  private final Elevator elevator;
  private final String elevatorId;
  private HttpServer server;

  public ElevatorServer(Elevator elevator, int port, String id) {
    this.port = port;
    this.elevator = elevator;
    this.elevatorId = id;
  }

  public void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress(port), 0);

    String basePath = "/api/v1/elevators/" + elevatorId;
    String statusPath = basePath + "/status";
    String stopsPath = basePath + "/stops";
    String checkRequestCostPath = basePath + "/checkrequestcost";

    HttpHandler commandHandler = new ElevatorHandler(elevatorId, elevator);

    server.createContext(basePath, commandHandler);
    server.setExecutor(null);
    server.start();

    System.out.println("ElevatorServer [" + elevatorId + "] is listening on port " + port);
    System.out.println(" -> GET  status: http://localhost:" + port + statusPath);
    System.out.println(" -> POST stops:  http://localhost:" + port + stopsPath);
    System.out.println(
        " -> POST checkrequestcost:  http://localhost:" + port + checkRequestCostPath);
  }

  public void stop() {
    if (server != null) {
      server.stop(0);
      System.out.println("ElevatorServer [" + elevatorId + "] stopped.");
    }
  }
}

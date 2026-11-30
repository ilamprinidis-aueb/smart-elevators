package centralelements;

import java.io.IOException;
import java.net.InetSocketAddress;
import com.sun.net.httpserver.HttpServer;

import centralelements.Handlers.DispatchHandler;
import centralelements.Handlers.RegistrationHandler;


public class CentralServer {
    private final int port;
    private HttpServer server;

    private DispatchAlgorithm dispatchAlgorithm;
    
    public void setDispatchAlgorithm(DispatchAlgorithm a) {
        dispatchAlgorithm=a;
    }

    public CentralServer(int port) {
        System.out.println("Central server deployed!");
        this.port = port;
        // The algorithm is mentioned by reference, so when it changes, commandHandler also updates
    }

    public void start() throws IOException {


        server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/api/v1/central/requests", new DispatchHandler(dispatchAlgorithm));
        server.createContext("/api/v1/central/elevators", new RegistrationHandler(dispatchAlgorithm));

        server.setExecutor(null); //default Executor
        server.start();
        
        System.out.println("DispatchServer is listening on port " + port + 
                           " at endpoint http://localhost:" + port);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            System.out.println("Dispatch Server stopped.");
        }
    }
}
package centralelements;

import centralelements.Handlers.RegistrationHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashSet;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestRegistrationHandler {

    private HttpServer server;
    private HttpClient client;
    private String baseUrl;
    private FakeAlgorithm fakeAlgorithm;

    // Simple fake algorithm that stores only elevator IDs
    private static class FakeAlgorithm extends DispatchAlgorithm {
        Set<String> elevators = new HashSet<>();

        @Override
        protected String decider(int from, int to) {
            return "A";
        }

        @Override
        public void registerElevator(String id) {
            elevators.add(id);
        }

        @Override
        public void unregisterElevator(String id) {
            if (!elevators.remove(id)) {
                throw new NoSuchElementException();
            }
        }
    }

    // Start a test server before each test
    @Before
    public void setUp() throws IOException {
        fakeAlgorithm = new FakeAlgorithm();
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/", new RegistrationHandler(fakeAlgorithm, -2, 10));
        server.start();

        baseUrl = "http://localhost:" + server.getAddress().getPort();
        client = HttpClient.newHttpClient();
    }

    // Stop the server after each test
    @After
    public void tearDown() {
        server.stop(0);
    }

    // Helper method to send HTTP requests (POST, DELETE, GET)
    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .build();

        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    public void testRegisterValidElevator() throws Exception {
        HttpResponse<String> res = send("POST", "/api/v1/central/elevators/register", "{\"elevatorId\":\"A\"}");
        Assert.assertEquals(201, res.statusCode());
        Assert.assertTrue(fakeAlgorithm.elevators.contains("A"));
    }

    @Test
    public void testRegisterBlankId() throws Exception {
        HttpResponse<String> res = send("POST", "/api/v1/central/elevators/register", "{\"elevatorId\":\"   \"}");
        Assert.assertEquals(400, res.statusCode());
    }

    @Test
    public void testRegisterMissingId() throws Exception {
        HttpResponse<String> res = send("POST", "/api/v1/central/elevators/register", "{}");
        Assert.assertEquals(400, res.statusCode());
    }

    @Test
    public void testRegisterBadJson() throws Exception {
        HttpResponse<String> res = send("POST", "/api/v1/central/elevators/register", "not json");
        Assert.assertEquals(400, res.statusCode());
    }

    @Test
    public void testDeleteExistingElevator() throws Exception {
        fakeAlgorithm.registerElevator("B");
        HttpResponse<String> res = send("DELETE", "/api/v1/central/elevators/B", null);
        Assert.assertEquals(200, res.statusCode());
        Assert.assertFalse(fakeAlgorithm.elevators.contains("B"));
    }

    @Test
    public void testDeleteMissingElevator() throws Exception {
        HttpResponse<String> res = send("DELETE", "/api/v1/central/elevators/X", null);
        Assert.assertEquals(404, res.statusCode());
    }

    @Test
    public void testWrongMethod() throws Exception {
        HttpResponse<String> res = send("GET", "/api/v1/central/elevators/register", null);
        Assert.assertEquals(405, res.statusCode());
    }

    @Test
    public void testUnknownPath() throws Exception {
        HttpResponse<String> res = send("GET", "/api/v1/central/other", null);
        Assert.assertEquals(404, res.statusCode());
    }
}

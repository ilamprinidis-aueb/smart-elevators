package elevatorpackage.Handlers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import elevatorpackage.Elevator;
import elevatorpackage.Elevator.ElevatorStatusResponse;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestElevatorHandler {
  private static final String ELEVATOR_ID = "A";
  private static final int TEST_PORT = 8093;
  private static final String BASE_PATH = "/api/v1/elevators/" + ELEVATOR_ID;
  private static final String BASE_URL = "http://localhost:" + TEST_PORT + BASE_PATH;

  private Elevator elevator;
  private HttpServer server;
  private HttpClient client;
  private ObjectMapper mapper;

  @Before
  public void setup() throws Exception {
    // Start an elevator and mount ElevatorHandler directly on a test HttpServer
    Elevator.oneSecond = 50;
    elevator = new Elevator(1.7, 2.0, 2.4, 2.0, ELEVATOR_ID, 2);
    elevator.elevatorStart();

    server = HttpServer.create(new InetSocketAddress(TEST_PORT), 0);
    server.createContext(BASE_PATH, new ElevatorHandler(ELEVATOR_ID, elevator));
    server.setExecutor(null);
    server.start();

    client = HttpClient.newHttpClient();
    mapper = new ObjectMapper();
  }

  @After
  public void tearDown() {
    // Stop both the test HttpServer and the elevator after every test
    if (server != null) {
      server.stop(0);
    }
    if (elevator != null) {
      elevator.stop();
    }
    Elevator.oneSecond = 1000;
  }

  @Test(expected = IllegalArgumentException.class)
  public void testConstructorRejectsNullElevator() {
    new ElevatorHandler(ELEVATOR_ID, null);
  }

  @Test
  public void testGetStatusReturns200() throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder().uri(URI.create(BASE_URL + "/status")).GET().build();

    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

    Assert.assertEquals("failure - expected HTTP 200", 200, response.statusCode());
    Assert.assertEquals(
        "failure - wrong Content-Type header",
        "application/json; charset=UTF-8",
        response.headers().firstValue("Content-Type").orElse(""));

    ElevatorStatusResponse status = mapper.readValue(response.body(), ElevatorStatusResponse.class);
    Assert.assertEquals("failure - wrong elevator ID", ELEVATOR_ID, status.elevatorId());
    Assert.assertEquals("failure - wrong operating state", "NORMAL", status.operatingState());
    Assert.assertEquals("failure - wrong floor", 0, status.currentFloor());
  }

  @Test
  public void testPostValidStopReturns200() throws Exception {
    String jsonBody = "{\"sourceFloor\": 0, \"destinationFloor\": 3}";

    HttpRequest request =
        HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/stops"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
            .build();

    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

    Assert.assertEquals("failure - expected HTTP 200", 200, response.statusCode());
    Assert.assertEquals("failure - expected body 200", "200", response.body());
  }

  @Test
  public void testPostStopOutOfBoundsReturns400() throws Exception {
    // Default shaft limits are [0, 20], so floor 99 must be rejected with 400
    String jsonBody = "{\"sourceFloor\": 0, \"destinationFloor\": 99}";

    HttpRequest request =
        HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/stops"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
            .build();

    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

    Assert.assertEquals("failure - out-of-bounds floor should return 400", 400, response.statusCode());
    Assert.assertEquals("failure - body should match status 400", "400", response.body());
  }

  @Test
  public void testPostStopMalformedOrNullJsonReturns400() throws Exception {
    String[] invalidBodies = {"{broken json", "null"};

    for (String body : invalidBodies) {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(BASE_URL + "/stops"))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(body))
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

      Assert.assertEquals("failure - invalid body should return 400", 400, response.statusCode());
      Assert.assertEquals("failure - expected body 400", "400", response.body());
    }
  }

  @Test
  public void testPostCheckRequestCostReturns200() throws Exception {
    String jsonBody = "{\"sourceFloor\": 1, \"destinationFloor\": 4}";

    HttpRequest request =
        HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/checkrequestcost"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
            .build();

    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

    Assert.assertEquals("failure - expected HTTP 200", 200, response.statusCode());
    long cost = Long.parseLong(response.body());
    Assert.assertTrue("failure - cost should be non-negative", cost >= 0);
  }

  @Test
  public void testPostCheckRequestCostInvalidJsonReturns400() throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/checkrequestcost"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{bad json"))
            .build();

    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

    Assert.assertEquals("failure - invalid JSON should return 400", 400, response.statusCode());
    Assert.assertEquals("failure - expected body 400", "400", response.body());
  }

  @Test
  public void testWrongMethodReturns405ForAllEndpoints() throws Exception {
    // GET on /stops and /checkrequestcost, DELETE on /status
    HttpRequest[] wrongRequests = {
      HttpRequest.newBuilder().uri(URI.create(BASE_URL + "/status")).DELETE().build(),
      HttpRequest.newBuilder().uri(URI.create(BASE_URL + "/stops")).GET().build(),
      HttpRequest.newBuilder().uri(URI.create(BASE_URL + "/checkrequestcost")).GET().build()
    };

    for (HttpRequest req : wrongRequests) {
      HttpResponse<String> response = client.send(req, HttpResponse.BodyHandlers.ofString());
      Assert.assertEquals(
          "failure - expected HTTP 405 for " + req.uri(), 405, response.statusCode());
      Assert.assertEquals("failure - expected body 405", "405", response.body());
    }
  }

  @Test
  public void testUnknownPathReturns404() throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder().uri(URI.create(BASE_URL + "/unknown")).GET().build();

    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

    Assert.assertEquals("failure - unknown endpoint should return 404", 404, response.statusCode());
    Assert.assertEquals("failure - expected body 404", "404", response.body());
  }
}
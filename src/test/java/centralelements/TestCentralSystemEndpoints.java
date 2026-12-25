package centralelements;

import centralelements.Algorithms.NextElevatorInList;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

/** Tests the config, status and metrics endpoints and the floor validation of the CC. */
public class TestCentralSystemEndpoints {
  private static final int TEST_PORT = 8087;
  private static final String BASE = "http://localhost:" + TEST_PORT + "/api/v1/central";

  private CentralServer server;
  private SystemState state;
  private final HttpClient client = HttpClient.newHttpClient();
  private final ObjectMapper mapper = new ObjectMapper();

  @Before
  public void setup() throws IOException {
    DispatchAlgorithm algorithm = new NextElevatorInList();
    algorithm.registerElevator("A"); // no ElevatorClient: nothing is sent to real elevators
    state = new SystemState(4, 10);
    server = new CentralServer(TEST_PORT);
    server.setDispatchAlgorithm(algorithm);
    server.setSystemState(state);
    server.start();
  }

  @After
  public void tearDown() {
    server.stop();
  }

  private HttpResponse<String> send(String method, String path, String body) throws Exception {
    HttpRequest.BodyPublisher publisher =
        body == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(body);
    HttpRequest request =
        HttpRequest.newBuilder().uri(URI.create(BASE + path)).method(method, publisher).build();
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }

  private String ride(int from, int to) {
    return "{\"sourceFloor\":" + from + ",\"destinationFloor\":" + to + "}";
  }

  @Test
  public void testValidConfig() throws Exception {
    HttpResponse<String> r = send("PUT", "/config", "{\"totalElevators\":6,\"totalFloors\":30}");
    Assert.assertEquals(200, r.statusCode());
    Assert.assertEquals(200, mapper.readTree(r.body()).get("status").asInt());
    Assert.assertEquals(6, state.getTotalElevators());
    Assert.assertEquals(30, state.getTotalFloors());
  }

  @Test
  public void testConfigOutOfLimits() throws Exception {
    Assert.assertEquals(
        400, send("PUT", "/config", "{\"totalElevators\":1,\"totalFloors\":30}").statusCode());
    Assert.assertEquals(
        400, send("PUT", "/config", "{\"totalElevators\":21,\"totalFloors\":30}").statusCode());
    Assert.assertEquals(
        400, send("PUT", "/config", "{\"totalElevators\":4,\"totalFloors\":2}").statusCode());
    Assert.assertEquals(
        400, send("PUT", "/config", "{\"totalElevators\":4,\"totalFloors\":201}").statusCode());
    Assert.assertEquals(10, state.getTotalFloors()); // unchanged
  }

  @Test
  public void testConfigBadJson() throws Exception {
    Assert.assertEquals(400, send("PUT", "/config", "{\"totalElevators\":4}").statusCode());
    Assert.assertEquals(400, send("PUT", "/config", "not json").statusCode());
  }

  @Test
  public void testConfigWrongVerb() throws Exception {
    Assert.assertEquals(405, send("GET", "/config", null).statusCode());
  }

  @Test
  public void testConfigResetsMetrics() throws Exception {
    state.getMetrics().recordOverloadedRejection();
    send("PUT", "/config", "{\"totalElevators\":4,\"totalFloors\":10}");
    JsonNode m = mapper.readTree(send("GET", "/metrics", null).body());
    Assert.assertEquals(0, m.get("overloadedRejections").asInt());
  }

  @Test
  public void testStatus() throws Exception {
    HttpResponse<String> r = send("GET", "/status", null);
    Assert.assertEquals(200, r.statusCode());
    JsonNode json = mapper.readTree(r.body());
    Assert.assertEquals("OPERATIONAL", json.get("status").asText());
    Assert.assertTrue(json.get("timestamp").isInt());
    Assert.assertTrue(json.get("timestamp").asInt() >= 0);
  }

  @Test
  public void testMetricsFields() throws Exception {
    HttpResponse<String> r = send("GET", "/metrics", null);
    Assert.assertEquals(200, r.statusCode());
    JsonNode json = mapper.readTree(r.body());
    for (String field :
        new String[] {
          "averageWaitTimeSeconds",
          "averageJourneyTimeSeconds",
          "maxWaitTimeSeconds",
          "overloadedRejections"
        }) {
      Assert.assertTrue("missing " + field, json.has(field));
    }
  }

  @Test
  public void testRequestInsideBuilding() throws Exception {
    HttpResponse<String> r = send("POST", "/requests", ride(0, 9));
    Assert.assertEquals(200, r.statusCode());
    Assert.assertEquals("A", mapper.readTree(r.body()).get("assignedElevator").asText());
  }

  @Test
  public void testRequestOutsideBuilding() throws Exception {
    Assert.assertEquals(400, send("POST", "/requests", ride(0, 10)).statusCode());
    Assert.assertEquals(400, send("POST", "/requests", ride(-1, 3)).statusCode());
    Assert.assertEquals(400, send("POST", "/requests", ride(4, 4)).statusCode());
  }

  @Test
  public void testFloorLimitFollowsConfig() throws Exception {
    Assert.assertEquals(400, send("POST", "/requests", ride(0, 15)).statusCode());
    send("PUT", "/config", "{\"totalElevators\":4,\"totalFloors\":20}");
    Assert.assertEquals(200, send("POST", "/requests", ride(0, 15)).statusCode());
  }
}

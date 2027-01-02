package ui.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import ui.model.StatusResponseDto;

public class FloorUiServerTest {
  private static final int TEST_FLOOR = 2;
  private static final String ENDPOINT_PATH = "/api/v1/ui/" + TEST_FLOOR + "/message";

  private final HttpClient httpClient =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
  private final ObjectMapper objectMapper = new ObjectMapper();

  private FloorUiServer server;
  private String endpointUrl;

  @Before
  public void setUp() throws Exception {
    server = new FloorUiServer(TEST_FLOOR, 0);
    server.start();
    endpointUrl = "http://127.0.0.1:" + server.getPort() + ENDPOINT_PATH;
  }

  @After
  public void tearDown() {
    if (server != null) {
      server.stop();
    }
  }

  private HttpResponse<String> send(String method, String url, String body) throws Exception {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder().uri(URI.create(url)).timeout(Duration.ofSeconds(3));
    if (body == null) {
      builder.method(method, HttpRequest.BodyPublishers.noBody());
    } else {
      builder
          .header("Content-Type", "application/json; charset=UTF-8")
          .method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
    }
    return httpClient.send(
        builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  }

  private void assertStatusResponse(HttpResponse<String> response, int expectedStatus)
      throws Exception {
    assertEquals(expectedStatus, response.statusCode());
    assertEquals(
        "application/json; charset=UTF-8",
        response.headers().firstValue("Content-Type").orElse(""));
    StatusResponseDto body = objectMapper.readValue(response.body(), StatusResponseDto.class);
    assertEquals(expectedStatus, body.status());
  }

  @Test
  public void constructorRejectsOutOfRangePorts() {
    assertThrows(IllegalArgumentException.class, () -> new FloorUiServer(0, -1));
    assertThrows(IllegalArgumentException.class, () -> new FloorUiServer(0, 65536));
  }

  @Test
  public void getPortReturnsConfiguredPortBeforeStartAndBoundPortAfterStart() {
    FloorUiServer unstarted = new FloorUiServer(5, 0);
    assertEquals(0, unstarted.getPort());
    assertTrue(server.getPort() > 0);
    unstarted.stop();
  }

  @Test
  public void postValidMessageUpdatesActiveMessage() throws Exception {
    HttpResponse<String> response =
        send("POST", endpointUrl, "{\"message\":\"Elevator B out of service\"}");

    assertStatusResponse(response, 200);
    assertEquals("Elevator B out of service", server.getActiveMessage());
  }

  @Test
  public void postGreekUtf8MessageIsPreserved() throws Exception {
    String alert = "ΠΡΟΣΟΧΗ: Συναγερμός πυρκαγιάς.";
    HttpResponse<String> response =
        send("POST", endpointUrl, "{\"message\":\"" + alert + "\"}");

    assertStatusResponse(response, 200);
    assertEquals(alert, server.getActiveMessage());
  }

  @Test
  public void postMessageWithUnknownFieldsIsAccepted() throws Exception {
    HttpResponse<String> response =
        send("POST", endpointUrl, "{\"message\":\"Fire alarm\",\"severity\":\"HIGH\"}");

    assertStatusResponse(response, 200);
    assertEquals("Fire alarm", server.getActiveMessage());
  }

  @Test
  public void postNullMessageClearsActiveMessage() throws Exception {
    assertStatusResponse(
        send("POST", endpointUrl, "{\"message\":\"Temporary alert\"}"), 200);
    assertEquals("Temporary alert", server.getActiveMessage());

    HttpResponse<String> resetResponse = send("POST", endpointUrl, "{\"message\":null}");

    assertStatusResponse(resetResponse, 200);
    assertNull(server.getActiveMessage());
  }

  @Test
  public void postInvalidPayloadsReturn400AndPreserveActiveMessage() throws Exception {
    assertStatusResponse(send("POST", endpointUrl, "{\"message\":\"Active alert\"}"), 200);

    String[] invalidPayloads = {
      "",
      "{not valid json",
      "{}",
      "{\"other\":\"value\"}",
      "null",
      "[]",
      "\"just a string\"",
      "{\"message\":123}",
      "{\"message\":true}",
      "{\"message\":[\"a\"]}",
      "{\"message\":{}}",
      "{\"message\":\"ok\"} trailing",
      "{\"message\":\"ok\"} {}"
    };

    for (String payload : invalidPayloads) {
      HttpResponse<String> response = send("POST", endpointUrl, payload);
      assertStatusResponse(response, 400);
      assertEquals("Active alert", server.getActiveMessage());
    }
  }

  @Test
  public void unsupportedHttpMethodsReturn405() throws Exception {
    assertStatusResponse(send("GET", endpointUrl, null), 405);
    assertStatusResponse(send("PUT", endpointUrl, "{\"message\":\"test\"}"), 405);
    assertStatusResponse(send("DELETE", endpointUrl, null), 405);
  }

  @Test
  public void unexpectedSubpathReturns404() throws Exception {
    HttpResponse<String> response =
        send("POST", endpointUrl + "/extra", "{\"message\":\"test\"}");

    assertStatusResponse(response, 404);
  }

  @Test
  public void supportsNegativeBasementFloorEndpoint() throws Exception {
    FloorUiServer basementServer = new FloorUiServer(-1, 0);
    try {
      basementServer.start();
      String basementUrl =
          "http://127.0.0.1:" + basementServer.getPort() + "/api/v1/ui/-1/message";

      HttpResponse<String> response =
          send("POST", basementUrl, "{\"message\":\"Basement maintenance\"}");

      assertStatusResponse(response, 200);
      assertEquals("Basement maintenance", basementServer.getActiveMessage());
    } finally {
      basementServer.stop();
    }
  }
}
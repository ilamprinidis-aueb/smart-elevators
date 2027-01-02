package ui.client;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import ui.model.RideRequestDto;
import ui.model.RideResponseDto;

public class CentralClientTest {
  private static final String REQUESTS_PATH = "/api/v1/central/requests";

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final AtomicInteger stubStatus = new AtomicInteger(200);
  private final AtomicReference<String> stubBody =
      new AtomicReference<>("{\"status\":200,\"assignedElevator\":\"B\"}");
  private final AtomicReference<String> capturedMethod = new AtomicReference<>();
  private final AtomicReference<String> capturedContentType = new AtomicReference<>();
  private final AtomicReference<String> capturedAccept = new AtomicReference<>();
  private final AtomicReference<String> capturedBody = new AtomicReference<>();
  private final AtomicReference<CountDownLatch> delayLatch = new AtomicReference<>();

  private HttpServer stubServer;
  private CentralClient client;

  @Before
  public void setUp() throws Exception {
    stubServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    stubServer.createContext(
        REQUESTS_PATH,
        exchange -> {
          capturedMethod.set(exchange.getRequestMethod());
          capturedContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
          capturedAccept.set(exchange.getRequestHeaders().getFirst("Accept"));
          capturedBody.set(
              new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

          CountDownLatch latch = delayLatch.get();
          if (latch != null) {
            try {
              latch.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
            }
            exchange.close();
            return;
          }

          byte[] responseBytes = stubBody.get().getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
          exchange.sendResponseHeaders(stubStatus.get(), responseBytes.length);
          try (OutputStream os = exchange.getResponseBody()) {
            os.write(responseBytes);
          }
        });
    stubServer.setExecutor(null);
    stubServer.start();

    String baseUrl = "http://127.0.0.1:" + stubServer.getAddress().getPort();
    client = new CentralClient(baseUrl);
  }

  @After
  public void tearDown() {
    CountDownLatch latch = delayLatch.getAndSet(null);
    if (latch != null) {
      latch.countDown();
    }
    if (stubServer != null) {
      stubServer.stop(0);
    }
  }

  @Test
  public void sendRideRequestPostsExpectedPayloadAndParses200Response() throws Exception {
    RideResponseDto response = client.sendRideRequest(0, 5);

    assertEquals("POST", capturedMethod.get());
    assertEquals("application/json; charset=UTF-8", capturedContentType.get());
    assertEquals("application/json", capturedAccept.get());

    RideRequestDto sentPayload = objectMapper.readValue(capturedBody.get(), RideRequestDto.class);
    assertEquals(0, sentPayload.sourceFloor());
    assertEquals(5, sentPayload.destinationFloor());

    assertEquals(200, response.status());
    assertEquals("B", response.assignedElevator());
  }

  @Test
  public void sendRideRequestAccepts201AndIgnoresUnknownFields() throws Exception {
    stubStatus.set(201);
    stubBody.set("{\"status\":201,\"assignedElevator\":\"C\",\"extra\":\"ignored\"}");

    RideResponseDto response = client.sendRideRequest(3, 8);

    assertEquals(201, response.status());
    assertEquals("C", response.assignedElevator());
  }

  @Test
  public void sendRideRequestAllowsNullAssignedElevator() throws Exception {
    stubBody.set("{\"status\":200,\"assignedElevator\":null}");

    RideResponseDto response = client.sendRideRequest(1, 4);

    assertEquals(200, response.status());
    assertNull(response.assignedElevator());
  }

  @Test
  public void sendRideRequestSupportsNegativeSourceFloor() throws Exception {
    stubBody.set("{\"status\":200,\"assignedElevator\":\"A\"}");

    RideResponseDto response = client.sendRideRequest(-1, 7);

    RideRequestDto sentPayload = objectMapper.readValue(capturedBody.get(), RideRequestDto.class);
    assertEquals(-1, sentPayload.sourceFloor());
    assertEquals(7, sentPayload.destinationFloor());
    assertEquals("A", response.assignedElevator());
  }

  @Test
  public void sendRideRequestThrowsRuntimeExceptionOnHttp400() {
    stubStatus.set(400);
    stubBody.set("{\"status\":400,\"assignedElevator\":\"none\"}");

    RuntimeException ex =
        assertThrows(RuntimeException.class, () -> client.sendRideRequest(0, 999));

    assertTrue(ex.getMessage().contains("400"));
  }

  @Test
  public void sendRideRequestThrowsRuntimeExceptionOnHttp503() {
    stubStatus.set(503);
    stubBody.set("{\"status\":503,\"assignedElevator\":null}");

    RuntimeException ex = assertThrows(RuntimeException.class, () -> client.sendRideRequest(0, 5));

    assertTrue(ex.getMessage().contains("503"));
  }

  @Test
  public void sendRideRequestThrowsOnMalformedJsonResponse() {
    stubBody.set("{not-valid-json");

    assertThrows(IOException.class, () -> client.sendRideRequest(0, 5));
  }

  @Test
  public void sendRideRequestThrowsWhenServerIsDown() {
    stubServer.stop(0);
    stubServer = null;

    assertThrows(IOException.class, () -> client.sendRideRequest(0, 3));
  }

  @Test
  public void sendRideRequestThrowsOnTimeout() {
    delayLatch.set(new CountDownLatch(1));

    assertThrows(HttpTimeoutException.class, () -> client.sendRideRequest(0, 5));
  }
}

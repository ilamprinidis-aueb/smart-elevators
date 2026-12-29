package elevatorpackage;

import centralelements.Algorithms.NextElevatorInList;
import centralelements.CentralServer;
import centralelements.DispatchAlgorithm;
import datastructures.Pair;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestCentralClient {
  private static final int TEST_PORT = 8092;
  private static final int MIN_FLOOR = 0;
  private static final int MAX_FLOOR = 20;
  private static final String BASE_URL = "http://localhost:" + TEST_PORT;

  private CentralServer server;
  private DispatchAlgorithm dispatchAlgorithm;
  private CentralClient client;

  @Before
  public void setup() throws Exception {
    // Start a fresh CentralServer on a test port and create the client
    dispatchAlgorithm = new NextElevatorInList();
    server = new CentralServer(TEST_PORT, MIN_FLOOR, MAX_FLOOR);
    server.setDispatchAlgorithm(dispatchAlgorithm);
    server.start();

    client = new CentralClient(BASE_URL);
  }

  @After
  public void tearDown() {
    // Stop the server after each test to free the port
    if (server != null) {
      server.stop();
    }
  }

  @Test
  public void testRegisterElevatorSuccess() throws Exception {
    // Register elevator A and verify returned floor bounds and registration list
    Pair<Integer, Integer> bounds = client.registerElevator("A");

    Assert.assertNotNull("failure - expected non-null floor bounds", bounds);
    Assert.assertEquals("failure - wrong minFloor", Integer.valueOf(MIN_FLOOR), bounds.first);
    Assert.assertEquals("failure - wrong maxFloor", Integer.valueOf(MAX_FLOOR), bounds.second);
    Assert.assertTrue(
        "failure - elevator A should be registered",
        dispatchAlgorithm.getRegisteredElevators().contains("A"));
  }

  @Test
  public void testRegisterInvalidIdReturnsNull() throws Exception {
    // Null or blank elevator IDs should be rejected before contacting the server
    Assert.assertNull("failure - null ID should return null", client.registerElevator(null));
    Assert.assertNull("failure - blank ID should return null", client.registerElevator("   "));
    Assert.assertTrue(
        "failure - no elevator should be registered",
        dispatchAlgorithm.getRegisteredElevators().isEmpty());
  }

  @Test
  public void testUnregisterElevatorSuccess() throws Exception {
    // Register elevator A first, then unregister it
    client.registerElevator("A");
    Assert.assertTrue(
        "failure - precondition: elevator A should be registered",
        dispatchAlgorithm.getRegisteredElevators().contains("A"));

    boolean removed = client.unregisterElevator("A");

    Assert.assertTrue("failure - unregister should return true", removed);
    Assert.assertFalse(
        "failure - elevator A should no longer be registered",
        dispatchAlgorithm.getRegisteredElevators().contains("A"));
  }

  @Test
  public void testUnregisterUnknownOrInvalidIdReturnsFalse() throws Exception {
    // Unregistering a non-existent or invalid elevator ID should return false
    Assert.assertFalse(
        "failure - unregistering unknown elevator should return false",
        client.unregisterElevator("Z"));
    Assert.assertFalse(
        "failure - unregistering null ID should return false", client.unregisterElevator(null));
    Assert.assertFalse(
        "failure - unregistering blank ID should return false", client.unregisterElevator(""));
  }

  @Test
  public void testServerDownHandledGracefully() throws Exception {
    // Stop the server and ensure both methods fail safely without throwing exceptions
    server.stop();

    Assert.assertNull(
        "failure - register should return null when server is down", client.registerElevator("A"));
    Assert.assertFalse(
        "failure - unregister should return false when server is down",
        client.unregisterElevator("A"));
  }
}
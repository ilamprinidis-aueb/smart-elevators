package centralelements;

import centralelements.Algorithms.NextElevatorInList;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestNextElevatorInList {
  private DispatchAlgorithm algorithm;

  // No ElevatorClient is set, so addRequest() only decides and sends nothing over the network
  @Before
  public void setup() {
    algorithm = new NextElevatorInList();
  }

  @Test
  public void testNoElevatorsReturnsNull() throws InterruptedException {
    Assert.assertNull("failure - no elevator should be assigned", algorithm.addRequest(0, 5));
  }

  @Test
  public void testSingleElevatorServesEveryRequest() throws InterruptedException {
    algorithm.registerElevator("A");
    Assert.assertEquals("failure - wrong first elevator", "A", algorithm.addRequest(0, 5));
    Assert.assertEquals("failure - wrong second elevator", "A", algorithm.addRequest(3, 1));
  }

  // After the last elevator the algorithm starts again from the first one
  @Test
  public void testElevatorsTakeTurnsInRegistrationOrder() throws InterruptedException {
    algorithm.registerElevator("A");
    algorithm.registerElevator("B");
    Assert.assertEquals("failure - wrong first elevator", "A", algorithm.addRequest(0, 5));
    Assert.assertEquals("failure - wrong second elevator", "B", algorithm.addRequest(0, 5));
    Assert.assertEquals("failure - should return to the first", "A", algorithm.addRequest(0, 5));
  }

  @Test
  public void testUnregisteredElevatorIsNotAssigned() throws InterruptedException {
    algorithm.registerElevator("A");
    algorithm.registerElevator("B");
    algorithm.unregisterElevator("A");
    Assert.assertEquals("failure - only B is registered", "B", algorithm.addRequest(0, 5));
  }
}

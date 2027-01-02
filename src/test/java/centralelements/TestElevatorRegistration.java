package centralelements;

import centralelements.Algorithms.NextElevatorInList;
import java.util.Arrays;
import java.util.Collections;
import java.util.NoSuchElementException;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestElevatorRegistration {
  private DispatchAlgorithm algorithm;

  // DispatchAlgorithm is abstract, so we test its list through the simplest algorithm
  @Before
  public void setup() {
    algorithm = new NextElevatorInList();
  }

  @Test
  public void testNoElevatorsAtStart() {
    Assert.assertTrue(
        "failure - list should start empty", algorithm.getRegisteredElevators().isEmpty());
  }

  @Test
  public void testRegisterKeepsOrder() {
    algorithm.registerElevator("B");
    algorithm.registerElevator("A");
    Assert.assertEquals(
        "failure - wrong elevators or order",
        Arrays.asList("B", "A"),
        algorithm.getRegisteredElevators());
  }

  @Test
  public void testUnregisterRemovesOnlyThatElevator() {
    algorithm.registerElevator("A");
    algorithm.registerElevator("B");
    algorithm.registerElevator("C");
    algorithm.unregisterElevator("B");
    Assert.assertEquals(
        "failure - only B should be removed",
        Arrays.asList("A", "C"),
        algorithm.getRegisteredElevators());
  }

  // An unknown elevator is an error, and the registered ones must not be affected
  @Test
  public void testUnregisterUnknownElevatorThrows() {
    algorithm.registerElevator("A");
    Assert.assertThrows(NoSuchElementException.class, () -> algorithm.unregisterElevator("B"));
    Assert.assertEquals(
        "failure - A should still be registered",
        Collections.singletonList("A"),
        algorithm.getRegisteredElevators());
  }
}
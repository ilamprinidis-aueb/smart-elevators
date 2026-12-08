package centralelements;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestMetrics {
  private long now;
  private Metrics metrics;

  @Before
  public void setup() {
    now = 0;
    metrics = new Metrics(() -> now);
  }

  @Test
  public void testEmptyMetricsAreZero() {
    Metrics.Snapshot s = metrics.snapshot();
    Assert.assertEquals(0, s.averageWaitTimeSeconds());
    Assert.assertEquals(0, s.averageJourneyTimeSeconds());
    Assert.assertEquals(0, s.maxWaitTimeSeconds());
    Assert.assertEquals(0, s.overloadedRejections());
  }

  @Test
  public void testWaitAndJourneyTimes() {
    metrics.recordRequest("A", 0, 5);
    metrics.recordRequest("B", 2, 0);
    now = 10_000;
    metrics.elevatorAt("A", 0); // A picks up after 10s
    now = 20_000;
    metrics.elevatorAt("B", 2); // B picks up after 20s
    now = 40_000;
    metrics.elevatorAt("A", 5); // A journey 30s
    now = 30_000 + 20_000;
    metrics.elevatorAt("B", 0); // B journey 30s

    Metrics.Snapshot s = metrics.snapshot();
    Assert.assertEquals(15, s.averageWaitTimeSeconds());
    Assert.assertEquals(30, s.averageJourneyTimeSeconds());
    Assert.assertEquals(20, s.maxWaitTimeSeconds());
  }

  @Test
  public void testDestinationBeforePickupIsIgnored() {
    metrics.recordRequest("A", 3, 7);
    now = 5_000;
    metrics.elevatorAt("A", 7); // passes the destination before picking up
    Assert.assertEquals(0, metrics.snapshot().averageJourneyTimeSeconds());
    metrics.elevatorAt("A", 3);
    now = 9_000;
    metrics.elevatorAt("A", 7);
    Assert.assertEquals(5, metrics.snapshot().averageWaitTimeSeconds());
    Assert.assertEquals(4, metrics.snapshot().averageJourneyTimeSeconds());
  }

  @Test
  public void testOtherElevatorDoesNotCount() {
    metrics.recordRequest("A", 0, 5);
    now = 3_000;
    metrics.elevatorAt("B", 0);
    Assert.assertEquals(0, metrics.snapshot().maxWaitTimeSeconds());
  }

  @Test
  public void testResetClearsEverything() {
    metrics.recordRequest("A", 0, 5);
    now = 8_000;
    metrics.elevatorAt("A", 0);
    metrics.recordOverloadedRejection();
    metrics.reset();
    Metrics.Snapshot s = metrics.snapshot();
    Assert.assertEquals(0, s.maxWaitTimeSeconds());
    Assert.assertEquals(0, s.overloadedRejections());
    now = 20_000;
    metrics.elevatorAt("A", 5); // old trip was dropped
    Assert.assertEquals(0, metrics.snapshot().averageJourneyTimeSeconds());
  }
}

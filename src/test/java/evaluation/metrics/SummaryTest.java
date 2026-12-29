package evaluation.metrics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SummaryTest {

  @Test
  public void meanStdDevMinMaxOfThreeRuns() {
    Summary s = Summary.of(10, 20, 30);

    assertEquals(3, s.count());
    assertEquals(20.0, s.mean(), 1e-9);
    assertEquals(10.0, s.stdDev(), 1e-9); // τυπική απόκλιση δείγματος: sqrt((100+0+100)/2)
    assertEquals(10.0, s.min(), 1e-9);
    assertEquals(30.0, s.max(), 1e-9);
  }

  @Test
  public void oneRunHasNoSpread() {
    Summary s = Summary.of(7.5);

    assertEquals(7.5, s.mean(), 1e-9);
    assertEquals(0.0, s.stdDev(), 1e-9);
  }

  @Test
  public void missingValuesAreIgnored() {
    Summary s = Summary.of(Double.NaN, 4, 6);

    assertEquals(2, s.count());
    assertEquals(5.0, s.mean(), 1e-9);
  }

  @Test
  public void noValuesAtAll() {
    Summary s = Summary.of(Double.NaN, Double.NaN);

    assertEquals(0, s.count());
    assertTrue(Double.isNaN(s.mean()));
  }
}

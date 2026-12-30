package evaluation.scenario;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import org.junit.Test;

public class ScenarioReaderTest {

  @Test
  public void readsHeaderAndPassengersSortedByTime() {
    Scenario s =
        ScenarioReader.parse(
            List.of(
                "# name: test",
                "# elevators: 2",
                "# floors: 10",
                "# time_s, source, destination",
                "5, 3, 0",
                "",
                "0, 0, 7"));

    assertEquals("test", s.name());
    assertEquals(2, s.elevators());
    assertEquals(10, s.floors());
    assertEquals(2, s.passengers().size());
    assertEquals(0, s.passengers().get(0).timeS()); // ταξινομημένοι κατά χρόνο
    assertEquals(7, s.passengers().get(0).destination());
  }

  @Test
  public void reportsTheLineOfABadValue() {
    try {
      ScenarioReader.parse(List.of("# elevators: 2", "# floors: 10", "0, 0, 5", "1, zero, 5"));
      fail("έπρεπε να πετάξει εξαίρεση");
    } catch (IllegalArgumentException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("Γραμμή 4"));
    }
  }

  @Test(expected = IllegalArgumentException.class)
  public void needsBuildingSize() {
    ScenarioReader.parse(List.of("0, 0, 5"));
  }

  @Test
  public void rejectsNegativeTime() {
    try {
      ScenarioReader.parse(List.of("# elevators: 2", "# floors: 10", "-5, 0, 3"));
      fail("έπρεπε να πετάξει εξαίρεση");
    } catch (IllegalArgumentException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("αρνητικός χρόνος"));
    }
  }

  @Test
  public void rejectsWrongNumberOfValues() {
    try {
      ScenarioReader.parse(List.of("# elevators: 2", "# floors: 10", "0, 5"));
      fail("έπρεπε να πετάξει εξαίρεση");
    } catch (IllegalArgumentException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("περιμένω 3 τιμές"));
    }
  }
}

package evaluation.config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Path;
import org.junit.Test;

public class RunConfigTest {

  @Test
  public void readsAllOptions() {
    RunConfig c =
        RunConfig.parse(
            new String[] {
              "--cc", "http://localhost:8080/",
              "--elevators", "A=http://localhost:8081,B=http://localhost:8082",
              "--mode", "evaluate",
              "--scenario", "scenarios/up-peak-small.csv",
              "--poll", "250"
            });

    assertEquals("http://localhost:8080", c.ccUrl()); // η τελική κάθετος αφαιρείται
    assertEquals("http://localhost:8082", c.elevatorUrls().get("B"));
    assertEquals(Mode.EVALUATE, c.mode());
    assertEquals(Path.of("scenarios/up-peak-small.csv"), c.scenarioFile());
    assertEquals(250, c.pollIntervalMs());
  }

  @Test
  public void conformanceIsTheDefaultMode() {
    RunConfig c = RunConfig.parse(new String[] {"--cc", "http://localhost:8080"});

    assertEquals(Mode.CONFORMANCE, c.mode());
    assertNull(c.scenarioFile());
  }

  @Test
  public void lenientIsAFlagWithoutValue() {
    RunConfig strict = RunConfig.parse(new String[] {"--cc", "http://localhost:8080"});
    RunConfig lenient =
        RunConfig.parse(
            new String[] {
              "--cc",
              "http://localhost:8080",
              "--lenient",
              "--mode",
              "evaluate",
              "--scenario",
              "s.csv"
            });

    assertFalse(strict.lenient());
    assertTrue(lenient.lenient());
    assertEquals(Mode.EVALUATE, lenient.mode()); // το --lenient δεν "έφαγε" το επόμενο όρισμα
  }

  @Test
  public void readsTheEventPort() {
    RunConfig c =
        RunConfig.parse(
            new String[] {"--cc", "http://localhost:8080", "--listen", "9000", "--poll", "0"});

    assertEquals(Integer.valueOf(9000), c.listenPort());
    assertEquals(0, c.pollIntervalMs());
  }

  @Test(expected = IllegalArgumentException.class)
  public void noPollingNeedsEvents() {
    RunConfig.parse(new String[] {"--cc", "http://localhost:8080", "--poll", "0"});
  }

  @Test(expected = IllegalArgumentException.class)
  public void ccIsRequired() {
    RunConfig.parse(new String[] {"--mode", "conformance"});
  }

  @Test(expected = IllegalArgumentException.class)
  public void evaluateNeedsAScenario() {
    RunConfig.parse(new String[] {"--cc", "http://localhost:8080", "--mode", "evaluate"});
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsAnUnknownArgument() {
    RunConfig.parse(new String[] {"cc", "http://localhost:8080"});
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsAnOptionWithoutValue() {
    RunConfig.parse(new String[] {"--cc"});
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsAnUnknownMode() {
    RunConfig.parse(new String[] {"--cc", "http://localhost:8080", "--mode", "fast"});
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsAnElevatorWithoutUrl() {
    RunConfig.parse(new String[] {"--cc", "http://localhost:8080", "--elevators", "A"});
  }

  @Test
  public void readsRepeatAndCsv() {
    RunConfig c =
        RunConfig.parse(
            new String[] {
              "--cc",
              "http://localhost:8080",
              "--mode",
              "evaluate",
              "--scenario",
              "s.csv",
              "--repeat",
              "3",
              "--csv",
              "results/s.csv"
            });

    assertEquals(3, c.repeat());
    assertEquals(Path.of("results/s.csv"), c.csvFile());
  }

  @Test
  public void runsOnceWithoutCsvByDefault() {
    RunConfig c = RunConfig.parse(new String[] {"--cc", "http://localhost:8080"});

    assertEquals(1, c.repeat());
    assertNull(c.csvFile());
  }

  @Test(expected = IllegalArgumentException.class)
  public void repeatMustBePositive() {
    RunConfig.parse(new String[] {"--cc", "http://localhost:8080", "--repeat", "0"});
  }
}

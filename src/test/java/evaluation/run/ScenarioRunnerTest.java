package evaluation.run;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import evaluation.client.CentralApi;
import evaluation.client.ElevatorApi;
import evaluation.client.HttpJson;
import evaluation.fake.FakeCentral;
import evaluation.fake.FakeElevator;
import evaluation.metrics.RunMetrics;
import evaluation.scenario.Passenger;
import evaluation.scenario.Scenario;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** Ολόκληρη εκτέλεση σεναρίου πάνω σε ψεύτικο CC και ψεύτικο ανελκυστήρα. */
public class ScenarioRunnerTest {

  @Test
  public void allPassengersAreServedAndMeasured() throws Exception {
    Scenario scenario =
        new Scenario(
            "mini",
            1,
            10,
            List.of(
                new Passenger(1, 0, 0, 5),
                new Passenger(2, 0, 0, 3),
                new Passenger(3, 0, 4, 0),
                new Passenger(4, 0, 0, 99))); // μη έγκυρος όροφος: ο CC απαντά 400

    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false)) {
      HttpJson http = new HttpJson();
      ScenarioRunner runner =
          new ScenarioRunner(
              new CentralApi(http, cc.url()),
              new ElevatorApi(http, Map.of("A", a.url())),
              20,
              Duration.ofSeconds(10));

      RunMetrics m = runner.run(scenario);

      assertEquals(4, m.passengers());
      assertEquals(1, m.rejectedRequests());
      assertEquals(0, m.unservedPassengers());
      assertEquals(Map.of("A", 3), m.assignmentsPerElevator());
    }
  }

  @Test
  public void lenientModeRunsOnACentralSystemWithOnlyRequests() throws Exception {
    Scenario scenario =
        new Scenario(
            "team-like", 1, 10, List.of(new Passenger(1, 0, 0, 5), new Passenger(2, 0, 3, 0)));

    // Ο ψεύτικος CC έχει μόνο POST /requests, όπως ο CC της ομάδας στις 30/11.
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false, true)) {
      HttpJson http = new HttpJson();
      ScenarioRunner runner =
          new ScenarioRunner(
              new CentralApi(http, cc.url()),
              new ElevatorApi(http, Map.of("A", a.url())),
              20,
              Duration.ofSeconds(10),
              true);

      RunMetrics m = runner.run(scenario);

      assertEquals(2, m.passengers());
      assertEquals(0, m.unservedPassengers());
      assertEquals(3, runner.warnings().size()); // /status, /config, /metrics
      assertTrue(runner.warnings().get(0), runner.warnings().get(0).contains("/central/status"));
    }
  }

  @Test
  public void strictModeStillStopsOnACentralSystemWithOnlyRequests() throws Exception {
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false, true)) {
      ScenarioRunner runner =
          new ScenarioRunner(
              new CentralApi(new HttpJson(), cc.url()),
              new ElevatorApi(new HttpJson(), Map.of("A", a.url())),
              20,
              Duration.ofSeconds(1));
      try {
        runner.run(ONE);
        fail("έπρεπε να πετάξει IllegalStateException");
      } catch (IllegalStateException e) {
        assertTrue(e.getMessage(), e.getMessage().contains("--lenient"));
      }
    }
  }

  @Test
  public void theSameRunnerCanRepeatAScenario() throws Exception {
    Scenario scenario =
        new Scenario(
            "repeat", 1, 10, List.of(new Passenger(1, 0, 0, 2), new Passenger(2, 0, 3, 0)));

    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false)) {
      HttpJson http = new HttpJson();
      ScenarioRunner runner =
          new ScenarioRunner(
              new CentralApi(http, cc.url()),
              new ElevatorApi(http, Map.of("A", a.url())),
              20,
              Duration.ofSeconds(10));

      for (int i = 0;
          i < 3;
          i++) { // όπως το --repeat 3: κάθε εκτέλεση ξεκινά με καθαρό TripTracker
        RunMetrics m = runner.run(scenario);
        assertEquals(2, m.passengers());
        assertEquals(0, m.unservedPassengers());
      }
    }
  }

  private static final Scenario ONE =
      new Scenario("one", 1, 10, List.of(new Passenger(1, 0, 0, 5)));

  @Test
  public void explainsWhenTheCentralSystemIsNotRunning() throws Exception {
    ScenarioRunner runner =
        new ScenarioRunner(
            new CentralApi(new HttpJson(), "http://127.0.0.1:1"),
            new ElevatorApi(new HttpJson(), Map.of()),
            20,
            Duration.ofSeconds(1));
    try {
      runner.run(ONE);
      fail("έπρεπε να πετάξει IllegalStateException");
    } catch (IllegalStateException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("δεν απαντά"));
    }
  }

  @Test
  public void explainsWhenTheCentralSystemHasNoStatusEndpoint() throws Exception {
    // Ο ψεύτικος ανελκυστήρας δεν έχει /central/status, οπότε απαντά 404, όπως ο σημερινός CC της
    // ομάδας.
    try (FakeElevator notACentral = new FakeElevator("A")) {
      ScenarioRunner runner =
          new ScenarioRunner(
              new CentralApi(new HttpJson(), notACentral.url()),
              new ElevatorApi(new HttpJson(), Map.of()),
              20,
              Duration.ofSeconds(1));
      try {
        runner.run(ONE);
        fail("έπρεπε να πετάξει IllegalStateException");
      } catch (IllegalStateException e) {
        assertTrue(
            e.getMessage(), e.getMessage().contains("404") && e.getMessage().contains("/status"));
      }
    }
  }
}

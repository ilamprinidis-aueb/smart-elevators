package evaluation.run;

import static org.junit.Assert.assertEquals;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import evaluation.client.CentralApi;
import evaluation.client.ElevatorApi;
import evaluation.client.HttpJson;
import evaluation.fake.FakeCentral;
import evaluation.fake.FakeElevator;
import evaluation.metrics.RunMetrics;
import evaluation.scenario.Passenger;
import evaluation.scenario.Scenario;

/** Ολόκληρη εκτέλεση σεναρίου πάνω σε ψεύτικο CC και ψεύτικο ανελκυστήρα. */
public class ScenarioRunnerTest {

    @Test
    public void allPassengersAreServedAndMeasured() throws Exception {
        Scenario scenario = new Scenario("mini", 1, 10, List.of(
                new Passenger(1, 0, 0, 5),
                new Passenger(2, 0, 0, 3),
                new Passenger(3, 0, 4, 0),
                new Passenger(4, 0, 0, 99)));   // μη έγκυρος όροφος: ο CC απαντά 400

        try (FakeElevator a = new FakeElevator("A"); FakeCentral cc = new FakeCentral(a, "A", false)) {
            HttpJson http = new HttpJson();
            ScenarioRunner runner = new ScenarioRunner(new CentralApi(http, cc.url()),
                    new ElevatorApi(http, Map.of("A", a.url())), 20, Duration.ofSeconds(10));

            RunMetrics m = runner.run(scenario);

            assertEquals(4, m.passengers());
            assertEquals(1, m.rejectedRequests());
            assertEquals(0, m.unservedPassengers());
            assertEquals(Map.of("A", 3), m.assignmentsPerElevator());
        }
    }
}

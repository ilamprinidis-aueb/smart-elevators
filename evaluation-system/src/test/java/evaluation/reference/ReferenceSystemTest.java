package evaluation.reference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import evaluation.client.CentralApi;
import evaluation.client.ElevatorApi;
import evaluation.client.HttpJson;
import evaluation.conformance.CentralChecks;
import evaluation.conformance.Check;
import evaluation.conformance.CheckResult;
import evaluation.conformance.ConformanceSuite;
import evaluation.conformance.ElevatorChecks;
import evaluation.metrics.RunMetrics;
import evaluation.run.ScenarioRunner;
import evaluation.scenario.ScenarioGenerator;

/** Το σύστημα αναφοράς πρέπει να περνά ΟΛΟΥΣ τους ελέγχους του TS και να εξυπηρετεί ολόκληρο σενάριο. */
public class ReferenceSystemTest {

    @Test
    public void passesEveryConformanceCheck() throws Exception {
        try (ReferenceSystem ref = new ReferenceSystem(0, 20, 60)) {
            HttpJson http = new HttpJson();
            List<Check> checks = new ArrayList<>(CentralChecks.all(new CentralApi(http, ref.url())));
            checks.addAll(ElevatorChecks.all(new ElevatorApi(http, Map.of("A", ref.url(), "B", ref.url()))));

            List<CheckResult> results = new ConformanceSuite(checks).runAll();

            assertEquals(13, results.size()); // C1–C7 + E1–E3 για A και B
            for (CheckResult r : results) {
                assertTrue(r.id() + ": " + r.message(), r.passed());
            }
        }
    }

    @Test
    public void servesAScenarioWithEventsOnly() throws Exception {
        int tsPort;
        try (ServerSocket free = new ServerSocket(0)) { // βρίσκουμε ένα ελεύθερο port για το TS
            tsPort = free.getLocalPort();
        }
        try (ReferenceSystem ref = new ReferenceSystem(0, 20, 80, "http://127.0.0.1:" + tsPort)) {
            HttpJson http = new HttpJson();
            // pollIntervalMs = 0: δεν ρωτάμε ποτέ, μαθαίνουμε τα πάντα από τα γεγονότα των ανελκυστήρων.
            ScenarioRunner runner = new ScenarioRunner(new CentralApi(http, ref.url()),
                    new ElevatorApi(http, Map.of("A", ref.url(), "B", ref.url())), 0, Duration.ofSeconds(20))
                    .listenOn(tsPort);

            RunMetrics m = runner.run(ScenarioGenerator.interFloor(8, 2, 2, 8, 1));

            assertEquals(8, m.passengers());
            assertEquals(0, m.unservedPassengers());
            assertTrue(runner.eventsReceived() > 0);
            assertEquals(0, runner.eventsRejected());
        }
    }

    @Test
    public void servesAWholeScenarioEndToEnd() throws Exception {
        try (ReferenceSystem ref = new ReferenceSystem(0, 20, 80)) {
            HttpJson http = new HttpJson();
            ScenarioRunner runner = new ScenarioRunner(new CentralApi(http, ref.url()),
                    new ElevatorApi(http, Map.of("A", ref.url(), "B", ref.url())), 10, Duration.ofSeconds(20));

            RunMetrics m = runner.run(ScenarioGenerator.interFloor(8, 2, 2, 8, 1));

            assertEquals(8, m.passengers());
            assertEquals(0, m.rejectedRequests());
            assertEquals(0, m.unservedPassengers());
            assertTrue(m.averageWaitSeconds() > 0);
            assertTrue(m.averageJourneySeconds() >= m.averageWaitSeconds());
            assertNotNull(m.reportedByCentral());
        }
    }
}

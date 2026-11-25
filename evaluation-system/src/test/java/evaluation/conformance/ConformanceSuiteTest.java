package evaluation.conformance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import evaluation.client.CentralApi;
import evaluation.client.ElevatorApi;
import evaluation.client.HttpJson;
import evaluation.fake.FakeCentral;
import evaluation.fake.FakeElevator;

public class ConformanceSuiteTest {

    private static List<CheckResult> runAgainst(boolean misbehave) throws Exception {
        try (FakeElevator a = new FakeElevator("A"); FakeCentral cc = new FakeCentral(a, "A", misbehave)) {
            HttpJson http = new HttpJson();
            List<Check> checks = new ArrayList<>(CentralChecks.all(new CentralApi(http, cc.url())));
            checks.addAll(ElevatorChecks.all(new ElevatorApi(http, Map.of("A", a.url()))));
            return new ConformanceSuite(checks).runAll();
        }
    }

    @Test
    public void aSystemThatFollowsTheSpecPassesEverything() throws Exception {
        List<CheckResult> results = runAgainst(false);

        assertEquals(10, results.size()); // C1–C7 + E1–E3 για τον A
        for (CheckResult r : results) {
            assertTrue(r.id() + ": " + r.message(), r.passed());
        }
    }

    @Test
    public void detectsServerErrorInsteadOfBadRequest() throws Exception {
        CheckResult c5 = runAgainst(true).stream().filter(r -> r.id().equals("C5")).findFirst().orElseThrow();

        assertFalse(c5.passed());
        assertEquals("περίμενα 400, ήρθε 500", c5.message());
    }

    @Test
    public void aServerThatIsDownFailsWithoutCrashing() {
        CentralApi nowhere = new CentralApi(new HttpJson(), "http://127.0.0.1:1");
        List<CheckResult> results = new ConformanceSuite(CentralChecks.all(nowhere)).runAll();

        assertEquals(7, results.size());
        assertTrue(results.stream().noneMatch(CheckResult::passed));
    }
}

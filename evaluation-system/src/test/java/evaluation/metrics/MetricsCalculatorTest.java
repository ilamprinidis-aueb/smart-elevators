package evaluation.metrics;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.Test;

import evaluation.api.ElevatorStatus;
import evaluation.run.Snapshot;
import evaluation.run.Trip;
import evaluation.run.TripTracker;
import evaluation.scenario.Passenger;

public class MetricsCalculatorTest {

    @Test
    public void computesWaitJourneyAndDistribution() {
        TripTracker tracker = new TripTracker();
        // επιβάτης 1: αίτημα στο 0 s, μπαίνει στο 10 s, φτάνει στο 30 s
        tracker.register(new Trip(new Passenger(1, 0, 0, 5), "A", 0, 200, 10));
        // επιβάτης 2: αίτημα στο 0 s, μπαίνει στο 20 s, δεν φτάνει ποτέ
        tracker.register(new Trip(new Passenger(2, 0, 2, 8), "B", 0, 200, 20));
        // επιβάτης 3: απορρίφθηκε
        tracker.register(new Trip(new Passenger(3, 0, 0, 999), null, 0, 400, 30));

        tracker.onSnapshot(snap(10_000, "A", 0));
        tracker.onSnapshot(snap(20_000, "B", 2));
        tracker.onSnapshot(snap(30_000, "A", 5));

        RunMetrics m = MetricsCalculator.compute("test", tracker.trips(), null);

        assertEquals(3, m.passengers());
        assertEquals(1, m.rejectedRequests());
        assertEquals(1, m.unservedPassengers());
        assertEquals(15.0, m.averageWaitSeconds(), 0.001);   // (10 + 20) / 2
        assertEquals(20.0, m.maxWaitSeconds(), 0.001);
        assertEquals(30.0, m.averageJourneySeconds(), 0.001);
        assertEquals(20.0, m.averageApiLatencyMs(), 0.001);   // (10 + 20 + 30) / 3
        assertEquals(Map.of("A", 1, "B", 1), m.assignmentsPerElevator());
    }

    @Test
    public void emptyRunGivesZeros() {
        RunMetrics m = MetricsCalculator.compute("empty", List.of(), null);

        assertEquals(0, m.passengers());
        assertEquals(0.0, m.averageWaitSeconds(), 0.001);
    }

    private static Snapshot snap(long timeMs, String id, int floor) {
        return new Snapshot(timeMs, new ElevatorStatus(id, "NORMAL", floor, "IDLE", "OPEN", 0f, new int[0]));
    }
}

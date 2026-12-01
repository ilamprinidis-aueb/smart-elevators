package evaluation.run;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import evaluation.api.ElevatorStatus;
import evaluation.scenario.Passenger;

public class TripTrackerTest {

    private static Snapshot at(long timeMs, String id, int floor, String door) {
        return new Snapshot(timeMs, new ElevatorStatus(id, "NORMAL", floor, "IDLE", door, 0f, new int[0]));
    }

    @Test
    public void boardsAtSourceAndArrivesAtDestination() {
        TripTracker tracker = new TripTracker();
        Trip trip = new Trip(new Passenger(1, 0, 0, 5), "B", 1000, 200, 3);
        tracker.register(trip);

        tracker.onSnapshot(at(2000, "B", 3, "OPEN"));   // λάθος όροφος: τίποτα
        tracker.onSnapshot(at(4000, "B", 0, "CLOSE"));  // σωστός όροφος, κλειστές πόρτες: τίποτα
        assertFalse(trip.boarded());

        tracker.onSnapshot(at(5000, "B", 0, "OPEN"));
        tracker.onSnapshot(at(9000, "B", 5, "OPEN"));

        assertEquals(Long.valueOf(5000), trip.t1());
        assertEquals(Long.valueOf(9000), trip.t2());
        assertTrue(tracker.allArrived());
    }

    @Test
    public void ignoresOtherElevators() {
        TripTracker tracker = new TripTracker();
        Trip trip = new Trip(new Passenger(1, 0, 0, 5), "B", 0, 200, 3);
        tracker.register(trip);

        tracker.onSnapshot(at(1000, "A", 0, "OPEN"));

        assertNull(trip.t1());
    }

    @Test
    public void boardsAtOnceWhenTheElevatorIsAlreadyThereWithOpenDoors() {
        // Με γεγονότα δεν έρχεται νέα "φωτογραφία" αν τίποτα δεν αλλάξει, οπότε μετράει η τελευταία γνωστή.
        TripTracker tracker = new TripTracker();
        tracker.onSnapshot(at(500, "B", 0, "OPEN"));
        Trip trip = new Trip(new Passenger(1, 0, 0, 5), "B", 1000, 200, 3);

        tracker.register(trip);

        assertEquals(Long.valueOf(1000), trip.t1()); // μπήκε τη στιγμή του αιτήματος
    }

    @Test
    public void rejectedRequestsDoNotBlockTheEnd() {
        TripTracker tracker = new TripTracker();
        tracker.register(new Trip(new Passenger(1, 0, 0, 999), null, 0, 400, 3));

        assertTrue(tracker.allArrived());
    }
}

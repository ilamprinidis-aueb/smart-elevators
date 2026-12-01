package evaluation.run;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import evaluation.api.ElevatorStatus;

/**
 * Συμπεραίνει πότε μπήκε και πότε έφτασε κάθε επιβάτης, από τις "φωτογραφίες" των ανελκυστήρων:
 *  - μπήκε  όταν ο ανελκυστήρας του έχει ανοιχτές πόρτες στον όροφο αφετηρίας,
 *  - έφτασε όταν, ΑΦΟΥ μπήκε, ο ίδιος ανελκυστήρας έχει ανοιχτές πόρτες στον όροφο προορισμού.
 *
 * Οι "φωτογραφίες" έρχονται είτε από τον ElevatorPoller (ρωτάμε εμείς) είτε από τον EventServer
 * (μας στέλνει ο ανελκυστήρας). Τις μεθόδους τις καλούν πολλά threads, γι' αυτό είναι synchronized.
 */
public class TripTracker {

    private final List<Trip> trips = new ArrayList<>();
    /** Η τελευταία γνωστή κατάσταση κάθε ανελκυστήρα. */
    private final Map<String, ElevatorStatus> latest = new HashMap<>();

    public synchronized void register(Trip trip) {
        trips.add(trip);
        // Αν ο ανελκυστήρας του είναι ΗΔΗ στον όροφό του με ανοιχτές πόρτες, μπαίνει αμέσως.
        // Χωρίς αυτό, με γεγονότα θα περιμέναμε για πάντα: η κατάσταση δεν αλλάζει, άρα δεν έρχεται νέο γεγονός.
        ElevatorStatus s = trip.accepted() ? latest.get(trip.assignedElevator()) : null;
        if (s != null && s.doorsOpen() && s.currentFloor() == trip.passenger().source()) {
            trip.markBoarded(trip.t0());
        }
    }

    public synchronized void onSnapshot(Snapshot snapshot) {
        ElevatorStatus s = snapshot.status();
        if (s == null) {
            return;
        }
        latest.put(s.elevatorId(), s);
        if (!s.doorsOpen()) {
            return;
        }
        for (Trip trip : trips) {
            if (!trip.accepted() || !trip.assignedElevator().equals(s.elevatorId())) {
                continue;
            }
            if (!trip.boarded() && s.currentFloor() == trip.passenger().source()) {
                trip.markBoarded(snapshot.timeMs());
            } else if (trip.boarded() && !trip.arrived() && s.currentFloor() == trip.passenger().destination()
                    && snapshot.timeMs() > trip.t1()) {
                trip.markArrived(snapshot.timeMs());
            }
        }
    }

    /** Έχουν φτάσει όλοι όσοι έγιναν δεκτοί από τον CC; */
    public synchronized boolean allArrived() {
        return trips.stream().filter(Trip::accepted).allMatch(Trip::arrived);
    }

    public synchronized List<Trip> trips() {
        return List.copyOf(trips);
    }
}

package evaluation.run;

import java.util.ArrayList;
import java.util.List;

import evaluation.api.ElevatorStatus;

/**
 * Συμπεραίνει πότε μπήκε και πότε έφτασε κάθε επιβάτης, από τις "φωτογραφίες" των ανελκυστήρων:
 *  - μπήκε  όταν ο ανελκυστήρας του έχει ανοιχτές πόρτες στον όροφο αφετηρίας,
 *  - έφτασε όταν, ΑΦΟΥ μπήκε, ο ίδιος ανελκυστήρας έχει ανοιχτές πόρτες στον όροφο προορισμού.
 *
 * Τις μεθόδους τις καλούν δύο threads (αυτό που στέλνει επιβάτες και ο ElevatorPoller),
 * γι' αυτό είναι synchronized.
 */
public class TripTracker {

    private final List<Trip> trips = new ArrayList<>();

    public synchronized void register(Trip trip) {
        trips.add(trip);
    }

    public synchronized void onSnapshot(Snapshot snapshot) {
        ElevatorStatus s = snapshot.status();
        if (s == null || !s.doorsOpen()) {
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

package evaluation.reference;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

import evaluation.api.ElevatorStatus;

/**
 * Ένας προσομοιωμένος ανελκυστήρας του συστήματος αναφοράς.
 * Σε κάθε "βήμα" (tick) είτε μένει με ανοιχτές πόρτες, είτε κινείται έναν όροφο προς την επόμενη στάση,
 * είτε φτάνει και ανοίγει πόρτες. Οι στάσεις εξυπηρετούνται με τη σειρά που δόθηκαν (FIFO).
 */
class SimElevator {

    interface DoorsOpenListener {
        void onDoorsOpen(String elevatorId, int floor, long timeMs);
    }

    private final String id;
    private final DoorsOpenListener listener;
    private final LongSupplier clockMs;
    private final long doorMs;
    private final List<Integer> stops = new ArrayList<>();
    private int floor;
    private String direction = "IDLE";
    private long doorsOpenUntil;

    SimElevator(String id, DoorsOpenListener listener, LongSupplier clockMs, long doorMs) {
        this.id = id;
        this.listener = listener;
        this.clockMs = clockMs;
        this.doorMs = doorMs;
    }

    String id() {
        return id;
    }

    synchronized void addStop(int target) {
        if (stops.isEmpty() || stops.get(stops.size() - 1) != target) {
            stops.add(target);
        }
    }

    synchronized int pendingStops() {
        return stops.size();
    }

    synchronized int floor() {
        return floor;
    }

    /** Είναι αυτή τη στιγμή σταματημένος σε αυτόν τον όροφο με ανοιχτές πόρτες; */
    synchronized boolean doorsOpenAt(int f) {
        return floor == f && clockMs.getAsLong() < doorsOpenUntil;
    }

    /** Ένα βήμα της προσομοίωσης. Ο listener καλείται ΕΞΩ από το lock, για να μην υπάρξει deadlock. */
    void tick() {
        Integer openedAt = null;
        long now;
        synchronized (this) {
            now = clockMs.getAsLong();
            if (now < doorsOpenUntil) {
                return; // οι πόρτες είναι ακόμα ανοιχτές
            }
            if (stops.isEmpty()) {
                direction = "IDLE";
                return;
            }
            int target = stops.get(0);
            if (floor == target) {
                while (!stops.isEmpty() && stops.get(0) == floor) {
                    stops.remove(0);
                }
                doorsOpenUntil = now + doorMs;
                direction = stops.isEmpty() ? "IDLE" : (stops.get(0) > floor ? "UP" : "DOWN");
                openedAt = floor;
            } else {
                direction = target > floor ? "UP" : "DOWN";
                floor += target > floor ? 1 : -1;
            }
        }
        if (openedAt != null) {
            listener.onDoorsOpen(id, openedAt, now);
        }
    }

    synchronized ElevatorStatus status() {
        String door = clockMs.getAsLong() < doorsOpenUntil ? "OPEN" : "CLOSE";
        int[] next = stops.stream().mapToInt(Integer::intValue).toArray();
        return new ElevatorStatus(id, "NORMAL", floor, direction, door, 0f, next);
    }
}

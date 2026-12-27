package centralelements;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * Metrics Keeps the performance metrics of the central controller (api-specification.md 2.4).
 *
 * <p>Every dispatched request becomes a trip. The wait time of a trip is the time from the request
 * until its elevator is observed at the source floor, and the journey time is the time from the
 * pick-up until the elevator is observed at the destination floor. Elevator positions are fed in
 * with {@link #elevatorAt(String, int)}.
 */
public class Metrics {
  private static final class Trip {
    final String elevatorId;
    final int sourceFloor;
    final int destinationFloor;
    final long requestedAt;
    long pickedUpAt = -1;

    Trip(String elevatorId, int sourceFloor, int destinationFloor, long requestedAt) {
      this.elevatorId = elevatorId;
      this.sourceFloor = sourceFloor;
      this.destinationFloor = destinationFloor;
      this.requestedAt = requestedAt;
    }
  }

  public record Snapshot(
      int averageWaitTimeSeconds,
      int averageJourneyTimeSeconds,
      int maxWaitTimeSeconds,
      int overloadedRejections) {}

  private final LongSupplier clock;
  private final List<Trip> activeTrips = new ArrayList<>();
  private long waitCount;
  private long totalWaitMillis;
  private long maxWaitMillis;
  private long journeyCount;
  private long totalJourneyMillis;
  private int overloadedRejections;

  public Metrics() {
    this(System::currentTimeMillis);
  }

  /** Constructor with a custom clock, used by the tests. */
  public Metrics(LongSupplier clock) {
    this.clock = clock;
  }

  public synchronized void reset() {
    activeTrips.clear();
    waitCount = 0;
    totalWaitMillis = 0;
    maxWaitMillis = 0;
    journeyCount = 0;
    totalJourneyMillis = 0;
    overloadedRejections = 0;
  }

  /** Registers a request that was assigned to an elevator. */
  public synchronized void recordRequest(String elevatorId, int sourceFloor, int destinationFloor) {
    if (elevatorId == null) {
      return;
    }
    activeTrips.add(new Trip(elevatorId, sourceFloor, destinationFloor, clock.getAsLong()));
  }

  /** Counts a request that was rejected because the elevator was overloaded. */
  public synchronized void recordOverloadedRejection() {
    overloadedRejections++;
  }

  /** Updates the trips of an elevator with its current floor. */
  public synchronized void elevatorAt(String elevatorId, int floor) {
    long now = clock.getAsLong();
    Iterator<Trip> it = activeTrips.iterator();
    while (it.hasNext()) {
      Trip trip = it.next();
      if (!trip.elevatorId.equals(elevatorId)) {
        continue;
      }
      if (trip.pickedUpAt < 0) {
        if (floor == trip.sourceFloor) {
          trip.pickedUpAt = now;
          long wait = now - trip.requestedAt;
          waitCount++;
          totalWaitMillis += wait;
          maxWaitMillis = Math.max(maxWaitMillis, wait);
        }
      } else if (floor == trip.destinationFloor) {
        journeyCount++;
        totalJourneyMillis += now - trip.pickedUpAt;
        it.remove();
      }
    }
  }

  /** Drops the unfinished trips of an elevator that left the system. */
  public synchronized void elevatorRemoved(String elevatorId) {
    activeTrips.removeIf(t -> t.elevatorId.equals(elevatorId));
  }

  public synchronized Snapshot snapshot() {
    return new Snapshot(
        waitCount == 0 ? 0 : (int) Math.round(totalWaitMillis / 1000.0 / waitCount),
        journeyCount == 0 ? 0 : (int) Math.round(totalJourneyMillis / 1000.0 / journeyCount),
        (int) Math.round(maxWaitMillis / 1000.0),
        overloadedRejections);
  }
}

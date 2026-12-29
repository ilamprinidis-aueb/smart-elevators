package evaluation.run;

import evaluation.api.ApiResult;
import evaluation.api.ElevatorStatus;
import evaluation.client.ElevatorApi;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

/**
 * Σε δικό του thread, ρωτά ανά τακτά διαστήματα όλους τους ανελκυστήρες "πού είσαι;" (polling) και
 * δίνει κάθε απάντηση στον TripTracker.
 */
public class ElevatorPoller {

  private final ElevatorApi elevators;
  private final TripTracker tracker;
  private final long intervalMs;
  private final LongSupplier clockMs;
  private ScheduledExecutorService executor;
  private final AtomicInteger failedPolls = new AtomicInteger();

  /**
   * @param clockMs δίνει την τρέχουσα στιγμή σε ms από την αρχή του σεναρίου
   */
  public ElevatorPoller(
      ElevatorApi elevators, TripTracker tracker, long intervalMs, LongSupplier clockMs) {
    this.elevators = elevators;
    this.tracker = tracker;
    this.intervalMs = intervalMs;
    this.clockMs = clockMs;
  }

  public void start() {
    executor =
        Executors.newSingleThreadScheduledExecutor(
            r -> {
              Thread t = new Thread(r, "elevator-poller");
              t.setDaemon(true);
              return t;
            });
    executor.scheduleAtFixedRate(this::pollOnce, 0, intervalMs, TimeUnit.MILLISECONDS);
  }

  public void stop() {
    if (executor != null) {
      executor.shutdownNow();
    }
  }

  /** Πόσες ερωτήσεις προς ανελκυστήρες απέτυχαν (δεν ήρθε 200). */
  public int failedPolls() {
    return failedPolls.get();
  }

  void pollOnce() {
    for (String id : elevators.ids()) {
      ApiResult<ElevatorStatus> r = elevators.status(id);
      if (r.isOk() && r.body() != null) {
        tracker.onSnapshot(new Snapshot(clockMs.getAsLong(), r.body()));
      } else {
        failedPolls.incrementAndGet();
      }
    }
  }
}

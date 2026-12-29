package evaluation.run;

import evaluation.api.ApiResult;
import evaluation.api.ElevatorStatus;
import evaluation.client.ElevatorApi;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Σε δικό του thread, ρωτά ανά τακτά διαστήματα όλους τους ανελκυστήρες "πού είσαι;" (polling) και
 * δίνει κάθε απάντηση στον TripTracker. Αν κάποιος δεν απαντά, το λέει όσο τρέχει το σενάριο, για
 * να μην περιμένουμε άδικα ως το χρονικό όριο.
 */
public class ElevatorPoller {

  /** Μία χαμένη απάντηση μπορεί να είναι τυχαία. Τόσες στη σειρά σημαίνουν πρόβλημα. */
  static final int SILENT_AFTER = 3;

  private final ElevatorApi elevators;
  private final TripTracker tracker;
  private final long intervalMs;
  private final LongSupplier clockMs;
  private final Consumer<String> notices;

  /** Αποτυχίες στη σειρά, ανά ανελκυστήρα. Το αγγίζει μόνο το thread του polling. */
  private final Map<String, Integer> failedInRow = new HashMap<>();

  private ScheduledExecutorService executor;
  private final AtomicInteger failedPolls = new AtomicInteger();

  /**
   * @param clockMs δίνει την τρέχουσα στιγμή σε ms από την αρχή του σεναρίου
   * @param notices πού γράφουμε ότι ένας ανελκυστήρας δεν απαντά
   */
  public ElevatorPoller(
      ElevatorApi elevators,
      TripTracker tracker,
      long intervalMs,
      LongSupplier clockMs,
      Consumer<String> notices) {
    this.elevators = elevators;
    this.tracker = tracker;
    this.intervalMs = intervalMs;
    this.clockMs = clockMs;
    this.notices = notices;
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
      String problem = poll(id);
      if (problem == null) {
        failedInRow.remove(id);
        continue;
      }
      failedPolls.incrementAndGet();
      if (failedInRow.merge(id, 1, Integer::sum) == SILENT_AFTER) { // μία φορά, όχι σε κάθε ερώτηση
        notices.accept(
            "ο ανελκυστήρας "
                + id
                + " δεν δίνει κατάσταση ("
                + problem
                + "), "
                + SILENT_AFTER
                + " φορές στη σειρά. Έλεγξε το --elevators. Το σενάριο συνεχίζει, αλλά οι επιβάτες"
                + " του δεν μετριούνται.");
      }
    }
  }

  /** Ρωτά έναν ανελκυστήρα. Επιστρέφει null αν όλα πήγαν καλά, αλλιώς τι πήγε στραβά. */
  private String poll(String id) {
    ApiResult<ElevatorStatus> r;
    try {
      r = elevators.status(id);
    } catch (IllegalArgumentException e) {
      // Λάθος διεύθυνση, π.χ. χωρίς http://. Αν έβγαινε από εδώ, θα σταματούσε σιωπηλά όλο το
      // polling.
      return "λάθος διεύθυνση: " + e.getMessage();
    }
    if (r.httpCode() == -1) {
      return "καμία απάντηση";
    }
    if (!r.isOk()) {
      return "απάντησε " + r.httpCode();
    }
    if (r.body() == null) {
      return "η απάντηση δεν ταιριάζει με το spec";
    }
    tracker.onSnapshot(new Snapshot(clockMs.getAsLong(), r.body()));
    return null;
  }
}

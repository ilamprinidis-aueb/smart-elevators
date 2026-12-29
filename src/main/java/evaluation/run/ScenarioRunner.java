package evaluation.run;

import evaluation.api.ApiResult;
import evaluation.api.CentralMetrics;
import evaluation.api.CentralStatus;
import evaluation.api.RideResponse;
import evaluation.client.CentralApi;
import evaluation.client.ElevatorApi;
import evaluation.events.EventServer;
import evaluation.metrics.MetricsCalculator;
import evaluation.metrics.RunMetrics;
import evaluation.scenario.Passenger;
import evaluation.scenario.Scenario;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ο "μαέστρος" της λειτουργίας evaluate: εκτελεί ένα σενάριο από την αρχή ως το τέλος.
 *
 * <p>Αυστηρά (προεπιλογή): σταματά αν ο CC δεν έχει /status ή /config, όπως ορίζει το spec.
 * Ελαστικά (lenient): ό,τι λείπει από αυτά γίνεται προειδοποίηση και το σενάριο συνεχίζει μόνο με
 * όσα υπάρχουν (POST /central/requests και GET /elevators/{id}/status).
 */
public class ScenarioRunner {

  private final CentralApi central;
  private final ElevatorApi elevators;
  private final long pollIntervalMs;
  private final Duration timeout;
  private final boolean lenient;
  private final List<String> warnings = new ArrayList<>();
  private Integer listenPort;
  private int eventsReceived;
  private int eventsRejected;
  private Consumer<String> notices = message -> {};

  public ScenarioRunner(
      CentralApi central, ElevatorApi elevators, long pollIntervalMs, Duration timeout) {
    this(central, elevators, pollIntervalMs, timeout, false);
  }

  public ScenarioRunner(
      CentralApi central,
      ElevatorApi elevators,
      long pollIntervalMs,
      Duration timeout,
      boolean lenient) {
    this.central = central;
    this.elevators = elevators;
    this.pollIntervalMs = pollIntervalMs;
    this.timeout = timeout;
    this.lenient = lenient;
  }

  /**
   * Ακούμε και γεγονότα που στέλνουν οι ανελκυστήρες (POST /api/v1/evaluation/events) σε αυτό το
   * port. Τα γεγονότα και το polling τροφοδοτούν τον ίδιο TripTracker. Με pollIntervalMs = 0 μένουν
   * μόνο τα γεγονότα.
   */
  public ScenarioRunner listenOn(int port) {
    this.listenPort = port;
    return this;
  }

  /**
   * Πού γράφουμε ό,τι πρέπει να μάθει ο χρήστης ΟΣΟ τρέχει το σενάριο: ότι ένας ανελκυστήρας δεν
   * απαντά. Αν δεν οριστεί, δεν γράφεται τίποτα.
   */
  public ScenarioRunner notifyTo(Consumer<String> listener) {
    this.notices = listener;
    return this;
  }

  /** Πόσα γεγονότα ήρθαν από τους ανελκυστήρες στην τελευταία εκτέλεση (0 αν δεν ακούγαμε). */
  public int eventsReceived() {
    return eventsReceived;
  }

  /** Πόσα γεγονότα απορρίφθηκαν με 400. */
  public int eventsRejected() {
    return eventsRejected;
  }

  /** Ακούμε γεγονότα; */
  public boolean listening() {
    return listenPort != null;
  }

  /** Ό,τι παραλείψαμε στην ελαστική λειτουργία, για να τυπωθεί μαζί με τα αποτελέσματα. */
  public List<String> warnings() {
    return List.copyOf(warnings);
  }

  public RunMetrics run(Scenario scenario) throws InterruptedException {
    warnings.clear();
    // 1. Είναι ζωντανός ο CC;
    ApiResult<CentralStatus> status = central.status();
    if (status.httpCode() == -1) {
      throw new IllegalStateException("Ο CC δεν απαντά. Τρέχει στη διεύθυνση που δόθηκε στο --cc;");
    }
    if (!status.isOk() && lenient) {
      warnings.add(
          "ο CC απάντησε "
              + status.httpCode()
              + " στο GET /central/status: δεν ξέρουμε αν είναι OPERATIONAL");
    } else if (!status.isOk()) {
      throw new IllegalStateException(
          "Ο CC απάντησε "
              + status.httpCode()
              + " στο GET /central/status. "
              + "Το σενάριο χρειάζεται τα endpoints /status και /config του spec. "
              + "Τρέξε πρώτα τον έλεγχο συμμόρφωσης (χωρίς --mode) για να δεις τι λείπει, "
              + "ή πρόσθεσε --lenient για να τρέξει το σενάριο με όσα υπάρχουν.");
    } else if (status.body() == null || !"OPERATIONAL".equals(status.body().status())) {
      throw new IllegalStateException(
          "Ο CC δεν είναι OPERATIONAL (απάντησε: " + status.rawBody() + ")");
    }

    // 2. Στήνουμε το κτίριο (κάνει και reset στα metrics του CC).
    ApiResult<?> config = central.configure(scenario.elevators(), scenario.floors());
    if (!config.isOk() && lenient) {
      warnings.add(
          "ο CC απάντησε "
              + config.httpCode()
              + " στο PUT /central/config: το κτίριο έμεινε όπως ήταν ("
              + elevators.ids().size()
              + " ανελκυστήρες από το --elevators, ενώ το σενάριο ζητά "
              + scenario.elevators()
              + ")");
    } else if (!config.isOk()) {
      throw new IllegalStateException(
          "Ο CC απάντησε "
              + config.httpCode()
              + " στο PUT /central/config "
              + "("
              + scenario.elevators()
              + " ανελκυστήρες, "
              + scenario.floors()
              + " όροφοι).");
    }

    long start = System.currentTimeMillis();
    TripTracker tracker = new TripTracker();
    EventServer events = startEventServer(tracker, start);
    ElevatorPoller poller = null;
    if (pollIntervalMs > 0) {
      poller =
          new ElevatorPoller(
              elevators,
              tracker,
              pollIntervalMs,
              () -> System.currentTimeMillis() - start,
              notices);
      poller.start();
    }
    try {
      // 3. Στέλνουμε κάθε επιβάτη τη στιγμή που ορίζει το σενάριο.
      for (Passenger p : scenario.passengers()) {
        long waitMs = p.timeS() * 1000L - (System.currentTimeMillis() - start);
        if (waitMs > 0) {
          Thread.sleep(waitMs);
        }
        long t0 = System.currentTimeMillis() - start;
        ApiResult<RideResponse> r = central.requestRide(p.source(), p.destination());
        String assigned = r.body() == null ? null : r.body().assignedElevator();
        tracker.register(new Trip(p, r.isOk() ? assigned : null, t0, r.httpCode(), r.latencyMs()));
      }

      // 4. Περιμένουμε να φτάσουν όλοι, ή να λήξει το χρονικό όριο.
      long deadline = start + timeout.toMillis();
      while (!tracker.allArrived() && System.currentTimeMillis() < deadline) {
        Thread.sleep(Math.max(20, pollIntervalMs / 2));
      }
    } finally {
      if (poller != null) {
        poller.stop();
      }
      if (events != null) {
        eventsReceived = events.received();
        eventsRejected = events.rejected();
        events.close();
      }
    }

    // 5. Metrics του CC, για σύγκριση με τα δικά μας.
    ApiResult<CentralMetrics> ccMetrics = central.metrics();
    if (!ccMetrics.isOk() && lenient) {
      warnings.add(
          "ο CC απάντησε "
              + ccMetrics.httpCode()
              + " στο GET /central/metrics: μετράμε μόνο με τα δικά μας ρολόγια");
    }
    return MetricsCalculator.compute(
        scenario.name(), tracker.trips(), ccMetrics.isOk() ? ccMetrics.body() : null);
  }

  /**
   * Ξεκινά τον EventServer, αν ζητήθηκε. Κάθε γεγονός γίνεται "φωτογραφία" με την ώρα που ΕΦΤΑΣΕ
   * στο TS.
   */
  private EventServer startEventServer(TripTracker tracker, long start) {
    eventsReceived = 0;
    eventsRejected = 0;
    if (listenPort == null) {
      return null;
    }
    try {
      return new EventServer(
          listenPort,
          status -> tracker.onSnapshot(new Snapshot(System.currentTimeMillis() - start, status)));
    } catch (IOException e) {
      throw new IllegalStateException(
          "Δεν μπορώ να ακούσω γεγονότα στο port "
              + listenPort
              + " ("
              + e.getMessage()
              + "). Μήπως το χρησιμοποιεί ήδη άλλο πρόγραμμα;");
    }
  }
}

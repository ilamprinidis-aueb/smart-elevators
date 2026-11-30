package evaluation.run;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import evaluation.api.ApiResult;
import evaluation.api.CentralMetrics;
import evaluation.api.CentralStatus;
import evaluation.api.RideResponse;
import evaluation.client.CentralApi;
import evaluation.client.ElevatorApi;
import evaluation.metrics.MetricsCalculator;
import evaluation.metrics.RunMetrics;
import evaluation.scenario.Passenger;
import evaluation.scenario.Scenario;

/**
 * Ο "μαέστρος" της λειτουργίας evaluate: εκτελεί ένα σενάριο από την αρχή ως το τέλος.
 *
 * Αυστηρά (προεπιλογή): σταματά αν ο CC δεν έχει /status ή /config, όπως ορίζει το spec.
 * Ελαστικά (lenient): ό,τι λείπει από αυτά γίνεται προειδοποίηση και το σενάριο συνεχίζει
 * μόνο με όσα υπάρχουν (POST /central/requests και GET /elevators/{id}/status).
 */
public class ScenarioRunner {

    private final CentralApi central;
    private final ElevatorApi elevators;
    private final long pollIntervalMs;
    private final Duration timeout;
    private final boolean lenient;
    private final List<String> warnings = new ArrayList<>();

    public ScenarioRunner(CentralApi central, ElevatorApi elevators, long pollIntervalMs, Duration timeout) {
        this(central, elevators, pollIntervalMs, timeout, false);
    }

    public ScenarioRunner(CentralApi central, ElevatorApi elevators, long pollIntervalMs, Duration timeout,
            boolean lenient) {
        this.central = central;
        this.elevators = elevators;
        this.pollIntervalMs = pollIntervalMs;
        this.timeout = timeout;
        this.lenient = lenient;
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
            warnings.add("ο CC απάντησε " + status.httpCode() + " στο GET /central/status: δεν ξέρουμε αν είναι OPERATIONAL");
        } else if (!status.isOk()) {
            throw new IllegalStateException("Ο CC απάντησε " + status.httpCode() + " στο GET /central/status. "
                    + "Το σενάριο χρειάζεται τα endpoints /status και /config του spec. "
                    + "Τρέξε πρώτα τον έλεγχο συμμόρφωσης (χωρίς --mode) για να δεις τι λείπει, "
                    + "ή πρόσθεσε --lenient για να τρέξει το σενάριο με όσα υπάρχουν.");
        } else if (status.body() == null || !"OPERATIONAL".equals(status.body().status())) {
            throw new IllegalStateException("Ο CC δεν είναι OPERATIONAL (απάντησε: " + status.rawBody() + ")");
        }

        // 2. Στήνουμε το κτίριο (κάνει και reset στα metrics του CC).
        ApiResult<?> config = central.configure(scenario.elevators(), scenario.floors());
        if (!config.isOk() && lenient) {
            warnings.add("ο CC απάντησε " + config.httpCode() + " στο PUT /central/config: το κτίριο έμεινε όπως ήταν ("
                    + elevators.ids().size() + " ανελκυστήρες από το --elevators, ενώ το σενάριο ζητά "
                    + scenario.elevators() + ")");
        } else if (!config.isOk()) {
            throw new IllegalStateException("Ο CC απάντησε " + config.httpCode() + " στο PUT /central/config "
                    + "(" + scenario.elevators() + " ανελκυστήρες, " + scenario.floors() + " όροφοι).");
        }

        long start = System.currentTimeMillis();
        TripTracker tracker = new TripTracker();
        ElevatorPoller poller = new ElevatorPoller(elevators, tracker, pollIntervalMs,
                () -> System.currentTimeMillis() - start);
        poller.start();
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
                Thread.sleep(Math.max(1, pollIntervalMs / 2));
            }
        } finally {
            poller.stop();
        }

        // 5. Metrics του CC, για σύγκριση με τα δικά μας.
        ApiResult<CentralMetrics> ccMetrics = central.metrics();
        if (!ccMetrics.isOk() && lenient) {
            warnings.add("ο CC απάντησε " + ccMetrics.httpCode() + " στο GET /central/metrics: μετράμε μόνο με τα δικά μας ρολόγια");
        }
        return MetricsCalculator.compute(scenario.name(), tracker.trips(),
                ccMetrics.isOk() ? ccMetrics.body() : null);
    }
}

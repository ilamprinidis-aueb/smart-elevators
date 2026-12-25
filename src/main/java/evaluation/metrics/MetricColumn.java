package evaluation.metrics;

import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Μία αριθμητική στήλη των αποτελεσμάτων: όνομα για το CSV, ετικέτα για την οθόνη, και πώς βγαίνει
 * η τιμή. Η ίδια λίστα χρησιμοποιείται για το CSV και για τον μέσο όρο στην οθόνη, ώστε να μη
 * διαφωνούν ποτέ.
 */
public record MetricColumn(
    String csvName, String label, String unit, ToDoubleFunction<RunMetrics> value) {

  /** Η τιμή για μια εκτέλεση· NaN αν δεν υπάρχει (π.χ. ο CC δεν έδωσε metrics). */
  public double of(RunMetrics m) {
    return value.applyAsDouble(m);
  }

  /**
   * Μέσος όρος, τυπική απόκλιση, ελάχιστο και μέγιστο αυτής της στήλης πάνω σε πολλές εκτελέσεις.
   */
  public Summary summarize(List<RunMetrics> runs) {
    return Summary.of(runs.stream().mapToDouble(this::of).toArray());
  }

  public static final List<MetricColumn> ALL =
      List.of(
          new MetricColumn("passengers", "επιβάτες", "", RunMetrics::passengers),
          new MetricColumn("rejected", "απορρίφθηκαν από τον CC", "", RunMetrics::rejectedRequests),
          new MetricColumn("unserved", "δεν εξυπηρετήθηκαν", "", RunMetrics::unservedPassengers),
          new MetricColumn("avg_wait_s", "μέση αναμονή", "s", RunMetrics::averageWaitSeconds),
          new MetricColumn("max_wait_s", "μέγιστη αναμονή", "s", RunMetrics::maxWaitSeconds),
          new MetricColumn(
              "avg_journey_s", "μέση διαδρομή", "s", RunMetrics::averageJourneySeconds),
          new MetricColumn(
              "avg_api_latency_ms",
              "μέσος χρόνος απόκρισης",
              "ms",
              RunMetrics::averageApiLatencyMs),
          new MetricColumn(
              "cc_avg_wait_s",
              "CC: μέση αναμονή",
              "s",
              m ->
                  m.reportedByCentral() == null
                      ? Double.NaN
                      : m.reportedByCentral().averageWaitTimeSeconds()),
          new MetricColumn(
              "cc_max_wait_s",
              "CC: μέγιστη αναμονή",
              "s",
              m ->
                  m.reportedByCentral() == null
                      ? Double.NaN
                      : m.reportedByCentral().maxWaitTimeSeconds()),
          new MetricColumn(
              "cc_avg_journey_s",
              "CC: μέση διαδρομή",
              "s",
              m ->
                  m.reportedByCentral() == null
                      ? Double.NaN
                      : m.reportedByCentral().averageJourneyTimeSeconds()),
          new MetricColumn(
              "cc_rejections",
              "CC: απορρίψεις",
              "",
              m ->
                  m.reportedByCentral() == null
                      ? Double.NaN
                      : m.reportedByCentral().overloadedRejections()));
}

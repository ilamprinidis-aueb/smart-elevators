package evaluation.metrics;

import evaluation.api.CentralMetrics;
import java.util.Map;

/**
 * Τα αποτελέσματα μιας εκτέλεσης. Οι χρόνοι είναι σε δευτερόλεπτα. Αναμονή = από το αίτημα μέχρι να
 * μπει. Διαδρομή = από το αίτημα μέχρι να φτάσει.
 */
public record RunMetrics(
    String scenario,
    int passengers,
    int rejectedRequests,
    int unservedPassengers,
    double averageWaitSeconds,
    double maxWaitSeconds,
    double averageJourneySeconds,
    double averageApiLatencyMs,
    Map<String, Integer> assignmentsPerElevator,
    CentralMetrics reportedByCentral) {}

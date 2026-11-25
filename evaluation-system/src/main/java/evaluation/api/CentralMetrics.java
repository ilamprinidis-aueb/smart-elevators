package evaluation.api;

/** Απάντηση του GET /api/v1/central/metrics (spec §2.4). */
public record CentralMetrics(
        int averageWaitTimeSeconds,
        int averageJourneyTimeSeconds,
        int maxWaitTimeSeconds,
        int overloadedRejections) {
}

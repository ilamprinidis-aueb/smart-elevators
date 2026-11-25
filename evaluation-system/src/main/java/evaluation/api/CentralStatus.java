package evaluation.api;

/** Απάντηση του GET /api/v1/central/status (spec §2.3). */
public record CentralStatus(String status, int timestamp) {
}

package evaluation.api;

/** Σώμα του PUT /api/v1/central/config (spec §2.2). */
public record ConfigRequest(int totalElevators, int totalFloors) {
}

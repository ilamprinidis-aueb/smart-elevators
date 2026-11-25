package evaluation.api;

/** Σώμα του POST /api/v1/central/requests (spec §2.1). */
public record RideRequest(int sourceFloor, int destinationFloor) {
}

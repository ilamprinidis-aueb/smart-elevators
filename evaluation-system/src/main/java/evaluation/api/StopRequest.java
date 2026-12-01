package evaluation.api;

/**
 * Σώμα του POST /api/v1/elevators/{id}/stops (spec §3.1, από 30/11/2026):
 * ο ανελκυστήρας πάει πρώτα στο sourceFloor (παίρνει τον επιβάτη) και μετά στο destinationFloor.
 */
public record StopRequest(int sourceFloor, int destinationFloor) {
}

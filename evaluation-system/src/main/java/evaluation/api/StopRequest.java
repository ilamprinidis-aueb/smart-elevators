package evaluation.api;

/** Σώμα του POST /api/v1/elevators/{id}/stops (spec §3.1). */
public record StopRequest(int targetFloor) {
}

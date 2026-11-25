package evaluation.api;

/** Απάντηση του POST /api/v1/central/requests (spec §2.1). */
public record RideResponse(int status, String assignedElevator) {
}

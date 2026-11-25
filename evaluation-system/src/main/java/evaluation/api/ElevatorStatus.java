package evaluation.api;

/** Απάντηση του GET /api/v1/elevators/{id}/status (spec §3.3). */
public record ElevatorStatus(
        String elevatorId,
        String operatingState,
        int currentFloor,
        String direction,
        String doorState,
        float currentWeightKg,
        int[] nextStops) {

    /** Θεωρούμε ότι ο επιβάτης μπαίνει/βγαίνει όταν οι πόρτες είναι ανοιχτές ή ανοίγουν. */
    public boolean doorsOpen() {
        return "OPEN".equals(doorState) || "OPENING".equals(doorState);
    }
}

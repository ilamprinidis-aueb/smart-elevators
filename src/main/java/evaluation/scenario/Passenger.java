package evaluation.scenario;

/**
 * Ένας επιβάτης: τη στιγμή timeS (δευτερόλεπτα από την αρχή) ζητά να πάει από source σε
 * destination.
 */
public record Passenger(int id, int timeS, int source, int destination) {}

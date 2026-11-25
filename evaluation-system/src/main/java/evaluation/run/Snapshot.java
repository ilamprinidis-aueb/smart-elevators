package evaluation.run;

import evaluation.api.ElevatorStatus;

/** Μια "φωτογραφία" ενός ανελκυστήρα τη στιγμή timeMs (ms από την αρχή του σεναρίου). */
public record Snapshot(long timeMs, ElevatorStatus status) {
}

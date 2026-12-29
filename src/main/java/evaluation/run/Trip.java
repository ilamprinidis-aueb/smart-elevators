package evaluation.run;

import evaluation.scenario.Passenger;

/**
 * Η "ιστορία" ενός επιβάτη. Όλοι οι χρόνοι είναι ms από την αρχή του σεναρίου. t0 = έστειλε αίτημα,
 * t1 = μπήκε, t2 = έφτασε (null όσο δεν έχει συμβεί).
 */
public class Trip {

  private final Passenger passenger;
  private final String assignedElevator;
  private final long t0;
  private final int httpCode;
  private final long latencyMs;
  private Long t1;
  private Long t2;

  public Trip(Passenger passenger, String assignedElevator, long t0, int httpCode, long latencyMs) {
    this.passenger = passenger;
    this.assignedElevator = assignedElevator;
    this.t0 = t0;
    this.httpCode = httpCode;
    this.latencyMs = latencyMs;
  }

  public Passenger passenger() {
    return passenger;
  }

  public String assignedElevator() {
    return assignedElevator;
  }

  public long t0() {
    return t0;
  }

  public Long t1() {
    return t1;
  }

  public Long t2() {
    return t2;
  }

  public int httpCode() {
    return httpCode;
  }

  public long latencyMs() {
    return latencyMs;
  }

  /** Το αίτημα έγινε δεκτό από τον CC (200 και ανατέθηκε ανελκυστήρας). */
  public boolean accepted() {
    return httpCode == 200 && assignedElevator != null;
  }

  public boolean boarded() {
    return t1 != null;
  }

  public boolean arrived() {
    return t2 != null;
  }

  void markBoarded(long timeMs) {
    t1 = timeMs;
  }

  void markArrived(long timeMs) {
    t2 = timeMs;
  }
}

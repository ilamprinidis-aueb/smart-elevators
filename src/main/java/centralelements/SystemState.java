package centralelements;

/**
 * SystemState Holds the operating parameters of the central controller (number of elevators and
 * floors), its operating status, the time since the last (re)configuration and the performance
 * metrics. Shared by all HTTP handlers. See api-specification.md sections 2.2-2.4.
 */
public class SystemState {
  public static final int MIN_ELEVATORS = 2;
  public static final int MAX_ELEVATORS = 20;
  public static final int MIN_FLOORS = 3;
  public static final int MAX_FLOORS = 200;

  public static final int DEFAULT_ELEVATORS = 4;
  public static final int DEFAULT_FLOORS = 20;

  public enum Status {
    OPERATIONAL,
    EMERGENCY_STOP,
    NO_POWER
  }

  private int totalElevators;
  private int totalFloors;
  private volatile Status status = Status.OPERATIONAL;
  private long startMillis;
  private final Metrics metrics = new Metrics();

  public SystemState() {
    this(DEFAULT_ELEVATORS, DEFAULT_FLOORS);
  }

  public SystemState(int totalElevators, int totalFloors) {
    if (!configure(totalElevators, totalFloors)) {
      throw new IllegalArgumentException(
          "Invalid configuration: " + totalElevators + " elevators, " + totalFloors + " floors");
    }
  }

  /** Checks that the configuration is inside the limits the system supports. */
  public static boolean isValidConfig(int totalElevators, int totalFloors) {
    return totalElevators >= MIN_ELEVATORS
        && totalElevators <= MAX_ELEVATORS
        && totalFloors >= MIN_FLOORS
        && totalFloors <= MAX_FLOORS;
  }

  /**
   * Applies a new configuration, resets the metrics and restarts the timestamp counter.
   *
   * @return false (and changes nothing) if the configuration is outside the supported limits
   */
  public synchronized boolean configure(int totalElevators, int totalFloors) {
    if (!isValidConfig(totalElevators, totalFloors)) {
      return false;
    }
    this.totalElevators = totalElevators;
    this.totalFloors = totalFloors;
    this.startMillis = System.currentTimeMillis();
    metrics.reset();
    return true;
  }

  /** Floors are numbered 0 (ground floor) to totalFloors - 1. */
  public synchronized boolean isValidFloor(int floor) {
    return floor >= 0 && floor < totalFloors;
  }

  public synchronized int getTotalElevators() {
    return totalElevators;
  }

  public synchronized int getTotalFloors() {
    return totalFloors;
  }

  public Status getStatus() {
    return status;
  }

  public void setStatus(Status status) {
    this.status = status;
  }

  /** Seconds since the system started or since the last configuration. */
  public synchronized int getTimestampSeconds() {
    return (int) ((System.currentTimeMillis() - startMillis) / 1000);
  }

  public Metrics getMetrics() {
    return metrics;
  }
}

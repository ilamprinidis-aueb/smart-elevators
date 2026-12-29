package elevatorpackage;

import elevatorpackage.elevatorelements.Door;
import elevatorpackage.elevatorelements.Motor;
import elevatorpackage.elevatorelements.Door.DoorStatus;

public class SafetyController {

  private static final double ALIGNMENT_TOLERANCE_METERS = 0.05;
  private static final int EVACUATION_FLOOR = 0;

  private final Elevator elevator;
  final int minFloor;
  final int maxFloor;
  int peopleInside;

  private volatile boolean fireAlarmInitialized = false;
  private volatile boolean fireAlarmLocked = false;
  private volatile boolean emergencyNotified = false;
  private volatile boolean noPowerNotified = false;
  private volatile String lastError = null;

  public SafetyController(Elevator elevator, int minFloor, int maxFloor) {
    if (minFloor > maxFloor) {
      throw new IllegalArgumentException("minFloor cannot be greater than maxFloor.");
    }
    this.elevator = elevator;
    this.minFloor = minFloor;
    this.maxFloor = maxFloor;
  }

  // 1. SAFETY CHAIN (EN 81-20)


  /**
   * Κεντρικός έλεγχος πριν από κάθε βήμα κίνησης του κινητήρα.
   * Αν αποτύχει έστω μία συνθήκη, κόβει τον κινητήρα (MotorStatus.OFF).
  */
  public boolean assertSafeToMove(int dir) {
    // 1. Έλεγχος κατάστασης λειτουργίας (επιτρέπεται κίνηση μόνο σε NORMAL και FIRE_ALARM πριν το κλείδωμα)
    if (elevator.operatingState != Elevator.OperatingState.NORMAL
        && elevator.operatingState != Elevator.OperatingState.FIRE_ALARM
        || fireAlarmLocked) {
      cutMotorPower("Κίνηση μπλοκαρισμένη λόγω κατάστασης: " + elevator.operatingState);
      return false;
    }

    // 2. Έλεγχος πόρτας: απαγορεύεται η τροφοδοσία αν δεν είναι CLOSE
    if (elevator.door.getDoorStatus() != Door.DoorStatus.CLOSE) {
      cutMotorPower(
          "Μπλοκάρισμα κινητήρα: Η πόρτα δεν είναι κλειστή ("
              + elevator.door.getDoorStatus()
              + ").");
      return false;
    }

    // 3. Έλεγχος τερματικών διακοπτών φρεατίου (Shaft Limits)
    if (!checkShaftLimits(dir)) {
      return false;
    }

    elevator.motor.setMotorStatus(Motor.MotorStatus.ON);
    return true;
  }

  /**
   * Έλεγχος πριν το άνοιγμα των πορτών.
   * Πετάει IllegalStateException αν ο θάλαμος δεν είναι ευθυγραμμισμένος ή αν κινείται.
   */
  public void assertSafeToOpenDoors() {
    if (elevator.direction != Elevator.Direction.IDLE) {
      throw new IllegalStateException(
          "Απαγορεύεται το άνοιγμα πορτών όσο ο ανελκυστήρας κινείται (direction="
              + elevator.direction
              + ").");
    }

    if (!isAlignedWithFloor()) {
      double expectedAltitude = elevator.floor * Elevator.heightBetweenFloorsMeters;
      throw new IllegalStateException(
          String.format(
              "Απαγορεύεται το άνοιγμα πορτών: ο θάλαμος δεν είναι ευθυγραμμισμένος "
                  + "(altitude=%.3fm, floor=%d -> %.3fm).",
              elevator.altitude.getPosition(), elevator.floor, expectedAltitude));
    }
  }

  public boolean isAlignedWithFloor() {
    double currentAlt = elevator.altitude.getPosition();
    double floorAlt = elevator.floor * Elevator.heightBetweenFloorsMeters;
    return Math.abs(currentAlt - floorAlt) <= ALIGNMENT_TOLERANCE_METERS;
  }


  // 2. ΟΡΙΑ ΦΡΕΑΤΙΟΥ & ΕΛΕΓΧΟΣ ΑΙΤΗΜΑΤΩΝ (SHAFT LIMITS)

  /**
   * Ελέγχει τους τερματικούς διακόπτες πάνω/κάτω.
   * Σε υπέρβαση, κόβει ακαριαία τον κινητήρα, καταγράφει σφάλμα και γυρνάει σε EMERGENCY_STOP.
   */
  private boolean checkShaftLimits(int dir) {
    double currentAlt = elevator.altitude.getPosition();
    double minAlt = minFloor * Elevator.heightBetweenFloorsMeters;
    double maxAlt = maxFloor * Elevator.heightBetweenFloorsMeters;

    // Τερματικός διακόπτης κάτω
    if (dir == -1 && (currentAlt - minAlt) <= 0.0) {
      triggerLimitViolation(
          String.format(
              "Υπέρβαση κάτω ορίου φρεατίου! altitude=%.2fm < min=%.2fm (floor %d)",
              currentAlt, minAlt, minFloor));
      return false;
    }

    // Τερματικός διακόπτης πάνω
    if (dir == 1 && (currentAlt - maxAlt) >= 0.0) {
      triggerLimitViolation(
          String.format(
              "Υπέρβαση άνω ορίου φρεατίου! altitude=%.2fm > max=%.2fm (floor %d)",
              currentAlt, maxAlt, maxFloor));
      return false;
    }

    return true;
  }

  private void triggerLimitViolation(String errorMessage) {
    cutMotorPower(errorMessage);
    this.lastError = errorMessage;
    elevator.direction = Elevator.Direction.IDLE;
    elevator.setOperatingState(Elevator.OperatingState.EMERGENCY_STOP);
    System.err.println("[SAFETY ERROR - " + elevator.elevatorID + "] " + errorMessage);
  }

  public boolean isFloorWithinLimits(int floor) {
    return floor >= minFloor && floor <= maxFloor;
  }

  /**
   * Έλεγχος για κάθε νέο REST αίτημα πριν μπει στο Path.
   */
  public boolean canAcceptRequest(Elevator.ElevatorRequest request) {

    if (request == null) return  false;

    if (fireAlarmLocked || elevator.operatingState != Elevator.OperatingState.NORMAL) {
      System.err.println(
          "[SAFETY - "
              + elevator.elevatorID
              + "] Απόρριψη αιτήματος: ανελκυστήρας σε κατάσταση "
              + elevator.operatingState);
      return false;
    }

    if (!isFloorWithinLimits(request.sourceFloor())
        || !isFloorWithinLimits(request.destinationFloor())) {
      System.err.println(
          "[SAFETY - "
              + elevator.elevatorID
              + "] Απόρριψη αιτήματος εκτός ορίων ["
              + minFloor
              + ", "
              + maxFloor
              + "]: "
              + request);
      return false;
    }

    return true;
  }

  // 3. ΠΡΩΤΟΚΟΛΛΑ ΕΚΤΑΚΤΗΣ ΑΝΑΓΚΗΣ (EN 81-73, EMERGENCY STOP, NO POWER)

  /**
   * Πρωτόκολλο Πυρκαγιάς (EN 81-73).
   * Καλείται επαναληπτικά από το fireAlarm() της Elevator.
   */
  public void handleFireAlarm() {
    // Αν έχει ήδη ολοκληρωθεί η εκκένωση, μένει κλειδωμένος με MotorStatus.OFF μέχρι το reset
    if (fireAlarmLocked) {
      elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
      return;
    }
    int evacuationFloor = Math.max(minFloor, Math.min(maxFloor, EVACUATION_FLOOR));
    // Πρώτο βήμα μόλις ενεργοποιηθεί το FIRE_ALARM: καθαρισμός όλων των κανονικών στάσεων
    if (!fireAlarmInitialized) {
      peopleInside = elevator.peopleInside;
      fireAlarmInitialized = true;
      elevator.clearStops();
      System.err.println(
          "[FIRE ALARM - "
              + elevator.elevatorID
              + "] Ενεργοποίηση εκκένωσης προς όροφο "
              + evacuationFloor + " με " + peopleInside + " ανθρώπους μέσα");
    }

    double evacuationAlt = evacuationFloor * Elevator.heightBetweenFloorsMeters;
    double currentAlt = elevator.altitude.getPosition();

    // Περίπτωση Α: Έφτασε (ή είναι ήδη) στον όροφο εκκένωσης
    if (Math.abs(currentAlt - evacuationAlt) <= ALIGNMENT_TOLERANCE_METERS) {
      elevator.altitude.setPosition(evacuationAlt);
      elevator.floor = evacuationFloor;
      elevator.direction = Elevator.Direction.IDLE;

      if (elevator.door.getDoorStatus() != Door.DoorStatus.OPEN) {
        assertSafeToOpenDoors();
        elevator.motor.openDoor();
      }

      elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
      fireAlarmLocked = true;
      System.err.println(
          "[FIRE ALARM - "
              + elevator.elevatorID
              + "] Εκκένωση ολοκληρώθηκε στον όροφο "
              + evacuationFloor
              + ". Πόρτες OPEN, κινητήρας OFF. Αναμονή για reset.");
      return;
    }

    // Περίπτωση Β: Δεν είναι στον όροφο εκκένωσης -> κλείνει πόρτες αν είναι ανοιχτές
    if (elevator.door.getDoorStatus() != Door.DoorStatus.CLOSE) {
      elevator.motor.closeDoor();
      return;
    }

    // Άμεση μετάβαση στον όροφο εκκένωσης χωρίς στάσεις
    int dir = (currentAlt > evacuationAlt) ? -1 : 1;
    elevator.setEvacuationTarget(EVACUATION_FLOOR, dir == 1 ? Elevator.Direction.UP : Elevator.Direction.DOWN);
    elevator.moveTowards(dir);
  }

  /**
   * Πρωτόκολλο Emergency Stop.
   * Άμεσο MotorStatus.OFF, διατήρηση θέσης (μηχανικό φρένο), ειδοποίηση στην οθόνη.
   * Δεν ανοίγει πόρτες αν είναι μεταξύ ορόφων.
   */
  public void handleEmergencyStop() {
    elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
    elevator.direction = Elevator.Direction.IDLE;

    if (!emergencyNotified) {
      emergencyNotified = true;
      String alignmentMsg =
          isAlignedWithFloor()
              ? "Ευθυγραμμισμένος στον όροφο " + elevator.floor + "."
              : "Μεταξύ ορόφων — οι πόρτες παραμένουν κλειδωμένες.";
      System.err.println(
          "[EMERGENCY STOP - "
              + elevator.elevatorID
              + "] Κινητήρας OFF, μηχανικό φρένο ενεργό. "
              + alignmentMsg);
    }
  }

  /**
   * Πρωτόκολλο Διακοπής Ρεύματος (NO_POWER).
   * Άμεσο MotorStatus.OFF, διατήρηση θέσης (μηχανικό φρένο), ειδοποίηση στην οθόνη.
   * Δεν ανοίγει πόρτες αν είναι μεταξύ ορόφων.
   */
  public void handleNoPower() {
    elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
    elevator.direction = Elevator.Direction.IDLE;

    if (!noPowerNotified) {
      noPowerNotified = true;
      String alignmentMsg =
          isAlignedWithFloor()
              ? "Ευθυγραμμισμένος στον όροφο " + elevator.floor + "."
              : "Μεταξύ ορόφων — οι πόρτες παραμένουν κλειδωμένες.";
      System.err.println(
          "[NO POWER - "
              + elevator.elevatorID
              + "] Διακοπή ρεύματος! Κινητήρας OFF, μηχανικό φρένο ενεργό. "
              + alignmentMsg);
    }
  }

  /**
   * Επαναφορά του ανελκυστήρα σε κανονική λειτουργία (μετά από FIRE_ALARM / EMERGENCY_STOP / NO_POWER).
   */
  public void reset() {
    elevator.setOperatingState(Elevator.OperatingState.NORMAL);
    fireAlarmInitialized = false;
    if (elevator.door.getDoorStatus() == Door.DoorStatus.OPEN) {
      elevator.motor.closeDoor();
    }
    if(fireAlarmLocked) {
      elevator.clearStops();
    }
    peopleInside = 0;
    fireAlarmLocked = false;
    emergencyNotified = false;
    noPowerNotified = false;
    lastError = null;
    elevator.motor.setMotorStatus(Motor.MotorStatus.ON);
    System.out.println("[SAFETY - " + elevator.elevatorID + "] Reset ολοκληρώθηκε. Κατάσταση: NORMAL.");
  }

  private void cutMotorPower(String reason) {
    elevator.motor.setMotorStatus(Motor.MotorStatus.OFF);
    System.err.println("[SAFETY CHAIN - " + elevator.elevatorID + "] " + reason);
  }

  public String getLastError() {
    return lastError;
  }

  public boolean isFireAlarmLocked() {
    return fireAlarmLocked;
  }

  public int getMinFloor() {
    return minFloor;
  }

  public int getMaxFloor() {
    return maxFloor;
  }
}
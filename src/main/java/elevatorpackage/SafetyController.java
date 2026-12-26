package elevatorpackage;

import elevatorpackage.elevatorelements.Door;
import elevatorpackage.elevatorelements.Motor;

public class SafetyController {

    private static final double ALIGNMENT_TOLERANCE = 0.05; // meters
    private static final int EVACUATION_FLOOR = 0;

    private final Elevator elevator;
    private final Motor motor;
    private final Door door;
    private final int minFloor;
    private final int maxFloor;

    private boolean fireAlarmLocked = false;
    private String lastError = null;

    public SafetyController(Elevator elevator, Motor motor, Door door, int minFloor, int maxFloor) {
        this.elevator = elevator;
        this.motor = motor;
        this.door = door;
        this.minFloor = minFloor;
        this.maxFloor = maxFloor;
    }

    // --- 1. SAFETY CHAIN ---
    public boolean assertSafeToMove() {
        // Έλεγχος πόρτας, ορίων φρεατίου και κατάστασης
        return true;
    }

    public void assertSafeToOpenDoors() {
        // Έλεγχος ευθυγράμμισης και IDLE
    }

    public boolean isFloorWithinLimits(int floor) {
        return floor >= minFloor && floor <= maxFloor;
    }

    public boolean canAcceptRequests() {
        return !fireAlarmLocked && elevator.getOperatingState() == Elevator.OperatingState.NORMAL;
    }

    // --- 2. EMERGENCY PROTOCOLS ---
    public void handleFireAlarm() {
        // EN 81-73
    }

    public void handleEmergencyStop() {
        // Άμεσο MotorStatus.OFF, φρένο, μήνυμα
    }

    public void handleNoPower() {
        // Άμεσο MotorStatus.OFF, φρένο, μήνυμα
    }

    public void reset() {
        this.fireAlarmLocked = false;
        this.lastError = null;
        elevator.setOperatingState(Elevator.OperatingState.NORMAL);
    }
}


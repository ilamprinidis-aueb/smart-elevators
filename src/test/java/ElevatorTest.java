import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import org.junit.After;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import elevatorelements.Door.DoorStatus;

/**
 * Tests για την κλάση Elevator.
 *
 * Σημαντικό: ο constructor του Elevator ξεκινά ΜΟΝΟΣ του ένα thread και έναν
 * HTTP server. Άρα ο ανελκυστήρας "ζει" και κινείται ενώ το test τρέχει.
 * Γι' αυτό:
 *  - δίνουμε port 0 (= "διάλεξε εσύ, λειτουργικό, ένα ελεύθερο port"),
 *    ώστε να μη συγκρούονται οι servers μεταξύ τους,
 *  - μικραίνουμε το Elevator.oneSecond ώστε ο χρόνος να τρέχει ~100 φορές πιο γρήγορα,
 *  - περιμένουμε (waitUntil) να συμβεί κάτι, αντί να υποθέτουμε πόσο θα αργήσει,
 *  - σταματάμε όλους τους ανελκυστήρες στο @After.
 */
public class ElevatorTest {

    private static final double WIDTH = 1.7;
    private static final double LENGTH = 2.0;
    private static final double HEIGHT = 2.4;
    private static final double SPEED = 2.0;      // m/s
    private static final int ANY_FREE_PORT = 0;
    private static final long TIMEOUT_MS = 5000;  // μέγιστη αναμονή πριν πούμε "απέτυχε"

    private final List<Elevator> created = new ArrayList<>();

    @Before
    public void setup() {
        Elevator.index = 0;       // τα IDs ξεκινούν πάλι από το 'A' σε κάθε test
        Elevator.oneSecond = 10;  // 1 "δευτερόλεπτο" της προσομοίωσης = 10 ms
    }

    @After
    public void tearDown() {
        for (Elevator e : created) {
            e.stop();
        }
        Elevator.oneSecond = 1000; // επαναφορά, για να μην επηρεάσουμε άλλα tests
    }

    // ---------- βοηθητικές μέθοδοι ----------

    private Elevator newElevator() {
        Elevator e = new Elevator(WIDTH, LENGTH, HEIGHT, SPEED, ANY_FREE_PORT);
        created.add(e);
        return e;
    }

    /** Περιμένει μέχρι η συνθήκη να γίνει true. Αν περάσει το TIMEOUT_MS, το test αποτυγχάνει. */
    private static void waitUntil(String whatWeWaitFor, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + TIMEOUT_MS;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("Timeout: δεν συνέβη ποτέ -> " + whatWeWaitFor);
            }
            Thread.sleep(1);
        }
    }

    /** "Ήρεμος" ανελκυστήρας = σταματημένος, με κλειστές πόρτες, στον όροφο που θέλουμε. */
    private static boolean isIdleAt(Elevator e, int floor) {
        return e.getFloor() == floor
                && e.getDirection() == Elevator.Direction.IDLE
                && e.getDoorStatus() == DoorStatus.CLOSE;
    }

    // ---------- 1. Αρχική κατάσταση ----------

    @Test
    public void newElevatorStartsIdleAtGroundFloorWithDoorsClosed() {
        Elevator e = newElevator();

        assertEquals(0, e.getFloor());
        assertEquals(0.0, e.getAltitude(), 0.0001);
        assertEquals(Elevator.Direction.IDLE, e.getDirection());
        assertEquals(Elevator.OperatingState.NORMAL, e.getOperatingState());
        assertEquals(DoorStatus.CLOSE, e.getDoorStatus());
    }

    @Test
    public void elevatorsGetConsecutiveLetterIds() {
        assertEquals('A', newElevator().getElevatorID());
        assertEquals('B', newElevator().getElevatorID());
        assertEquals('C', newElevator().getElevatorID());
    }

    // ---------- 2. Κίνηση "με το χέρι" (moveTowards) ----------

    @Test
    public void floorChangesOnlyAfterTravellingAWholeFloorHeight() {
        Elevator e = newElevator(); // χωρίς στόχο το thread του μένει IDLE και δεν μας ενοχλεί
        double stepMeters = SPEED / e.getFps();                        // 2 / 4 = 0.5 m ανά βήμα
        int stepsPerFloor = (int) (e.getHeightBetweenFloors() / stepMeters); // 3 / 0.5 = 6 βήματα

        for (int i = 0; i < stepsPerFloor - 1; i++) {
            e.moveTowards(1);
        }
        assertEquals("Λίγο πριν τον 1ο όροφο, είμαστε ακόμα στο 0", 0, e.getFloor());

        e.moveTowards(1);
        assertEquals("Μετά από ολόκληρο ύψος ορόφου, είμαστε στον 1ο", 1, e.getFloor());
    }

    // ---------- 3. Κίνηση μέσω του thread (setTargetFloor) ----------

    @Test
    public void goesUpToRequestedFloorAndStops() throws InterruptedException {
        Elevator e = newElevator();

        e.setTargetFloor(3);

        waitUntil("ο ανελκυστήρας να σταματήσει στον 3ο", () -> isIdleAt(e, 3));
        assertEquals(3 * e.getHeightBetweenFloors(), e.getAltitude(), 0.0001);
    }

    @Test
    public void goesDownToBasement() throws InterruptedException {
        // Η προδιαγραφή API επιτρέπει αρνητικούς ορόφους για υπόγεια.
        Elevator e = newElevator();

        e.setTargetFloor(-2);

        waitUntil("ο ανελκυστήρας να σταματήσει στο υπόγειο -2", () -> isIdleAt(e, -2));
    }

    @Test
    public void opensDoorsWhenArriving() throws InterruptedException {
        Elevator e = newElevator();

        e.setTargetFloor(1);

        waitUntil("να ανοίξουν οι πόρτες στον 1ο",
                () -> e.getFloor() == 1 && e.getDoorStatus() == DoorStatus.OPEN);
        waitUntil("να ξανακλείσουν οι πόρτες", () -> isIdleAt(e, 1));
    }

    @Test
    public void servesStopsInTheOrderTheyWereGiven() throws InterruptedException {
        // Η ουρά είναι FIFO: όποιος όροφος δόθηκε πρώτος, εξυπηρετείται πρώτος.
        Elevator e = newElevator();
        List<Integer> floorsWhereDoorsOpened = new ArrayList<>();

        e.setTargetFloor(4);
        e.setTargetFloor(1);
        e.setTargetFloor(2);

        long deadline = System.currentTimeMillis() + TIMEOUT_MS;
        while (floorsWhereDoorsOpened.size() < 3 && System.currentTimeMillis() < deadline) {
            if (e.getDoorStatus() == DoorStatus.OPEN) {
                int floor = e.getFloor();
                if (floorsWhereDoorsOpened.isEmpty()
                        || floorsWhereDoorsOpened.get(floorsWhereDoorsOpened.size() - 1) != floor) {
                    floorsWhereDoorsOpened.add(floor);
                }
            }
            Thread.sleep(1);
        }

        assertEquals(List.of(4, 1, 2), floorsWhereDoorsOpened);
    }

    @Test
    public void requestForCurrentFloorJustOpensDoors() throws InterruptedException {
        Elevator e = newElevator();

        e.setTargetFloor(0);

        waitUntil("να ανοίξουν οι πόρτες στο ισόγειο", () -> e.getDoorStatus() == DoorStatus.OPEN);
        assertEquals(0, e.getFloor());
        waitUntil("να ξανακλείσουν οι πόρτες", () -> isIdleAt(e, 0));
    }

    // ---------- 4. Γνωστά bugs (περιμένουν διόρθωση από τον υπεύθυνο του Elevator) ----------

    @Ignore("BUG-1: getTargetFloor() πετάει NullPointerException όταν η ουρά είναι άδεια. "
            + "Βλ. docs/testing-log.md. Βγάλτε το @Ignore όταν διορθωθεί.")
    @Test
    public void getTargetFloorDoesNotCrashWhenThereIsNoTarget() {
        Elevator e = newElevator();

        e.getTargetFloor(); // σήμερα: NullPointerException

        assertTrue(true);
    }
}

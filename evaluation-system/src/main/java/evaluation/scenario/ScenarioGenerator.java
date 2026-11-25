package evaluation.scenario;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Φτιάχνει τα κλασικά σενάρια κίνησης ανελκυστήρων με "τυχαίους" επιβάτες.
 * Η τυχαιότητα ελέγχεται από ένα seed: ίδιο seed → ακριβώς οι ίδιοι επιβάτες,
 * ώστε όλα τα συστήματα να δοκιμάζονται στην ίδια κίνηση.
 */
public final class ScenarioGenerator {

    private ScenarioGenerator() {
    }

    /** Πρωινή αιχμή: 9 στους 10 ξεκινούν από το ισόγειο προς τα πάνω. */
    public static Scenario upPeak(int passengers, int durationS, int elevators, int floors, long seed) {
        Random r = new Random(seed);
        List<int[]> rows = new ArrayList<>();
        for (int i = 0; i < passengers; i++) {
            int time = r.nextInt(durationS);
            if (r.nextInt(10) < 9) {
                rows.add(new int[] { time, 0, 1 + r.nextInt(floors - 1) });
            } else {
                rows.add(interFloorTrip(r, time, floors));
            }
        }
        return build("up-peak (seed " + seed + ")", elevators, floors, rows);
    }

    /** Απογευματινή αιχμή: 9 στους 10 πηγαίνουν προς το ισόγειο. */
    public static Scenario downPeak(int passengers, int durationS, int elevators, int floors, long seed) {
        Random r = new Random(seed);
        List<int[]> rows = new ArrayList<>();
        for (int i = 0; i < passengers; i++) {
            int time = r.nextInt(durationS);
            if (r.nextInt(10) < 9) {
                rows.add(new int[] { time, 1 + r.nextInt(floors - 1), 0 });
            } else {
                rows.add(interFloorTrip(r, time, floors));
            }
        }
        return build("down-peak (seed " + seed + ")", elevators, floors, rows);
    }

    /** Μεσημέρι: τυχαίες μετακινήσεις μεταξύ ορόφων. */
    public static Scenario interFloor(int passengers, int durationS, int elevators, int floors, long seed) {
        Random r = new Random(seed);
        List<int[]> rows = new ArrayList<>();
        for (int i = 0; i < passengers; i++) {
            rows.add(interFloorTrip(r, r.nextInt(durationS), floors));
        }
        return build("inter-floor (seed " + seed + ")", elevators, floors, rows);
    }

    private static int[] interFloorTrip(Random r, int time, int floors) {
        int from = r.nextInt(floors);
        int to = r.nextInt(floors - 1);
        if (to >= from) {
            to++; // ποτέ ίδιος όροφος
        }
        return new int[] { time, from, to };
    }

    private static Scenario build(String name, int elevators, int floors, List<int[]> rows) {
        rows.sort(Comparator.comparingInt(row -> row[0]));
        List<Passenger> passengers = new ArrayList<>();
        for (int[] row : rows) {
            passengers.add(new Passenger(passengers.size() + 1, row[0], row[1], row[2]));
        }
        return new Scenario(name, elevators, floors, List.copyOf(passengers));
    }

    /** Γράφει το σενάριο σε CSV, στη μορφή που διαβάζει ο ScenarioReader. */
    public static void write(Scenario s, Path file) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("# name: " + s.name());
        lines.add("# elevators: " + s.elevators());
        lines.add("# floors: " + s.floors());
        lines.add("# time_s, source, destination");
        for (Passenger p : s.passengers()) {
            lines.add(p.timeS() + ", " + p.source() + ", " + p.destination());
        }
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    /** Φτιάχνει τα τυπικά σενάρια στον φάκελο που δίνεται (προεπιλογή: scenarios). */
    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args.length > 0 ? args[0] : "scenarios");
        long seed = args.length > 1 ? Long.parseLong(args[1]) : 42;
        write(upPeak(30, 60, 4, 20, seed), dir.resolve("up-peak.csv"));
        write(downPeak(30, 60, 4, 20, seed), dir.resolve("down-peak.csv"));
        write(interFloor(30, 60, 4, 20, seed), dir.resolve("inter-floor.csv"));
        Scenario burst = interFloor(40, 5, 4, 20, seed);
        write(new Scenario("stress: 40 επιβάτες σε 5 s (seed " + seed + ")", burst.elevators(), burst.floors(),
                burst.passengers()), dir.resolve("stress.csv"));
        System.out.println("Σενάρια γράφτηκαν στο " + dir.toAbsolutePath());
    }
}

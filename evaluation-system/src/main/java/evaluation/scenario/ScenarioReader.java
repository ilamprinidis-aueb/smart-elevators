package evaluation.scenario;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Διαβάζει ένα σενάριο από CSV:
 * <pre>
 * # name: up-peak
 * # elevators: 4
 * # floors: 20
 * # time_s, source, destination
 * 0, 0, 12
 * </pre>
 */
public final class ScenarioReader {

    private ScenarioReader() {
    }

    public static Scenario read(Path file) throws IOException {
        return parse(Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    public static Scenario parse(List<String> lines) {
        String name = "scenario";
        Integer elevators = null;
        Integer floors = null;
        List<Passenger> passengers = new ArrayList<>();

        for (int n = 0; n < lines.size(); n++) {
            String line = lines.get(n).trim();
            int lineNo = n + 1;
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("#")) {
                String[] kv = line.substring(1).split(":", 2);
                if (kv.length == 2) {
                    String key = kv[0].trim();
                    String value = kv[1].trim();
                    switch (key) {
                        case "name" -> name = value;
                        case "elevators" -> elevators = number(value, lineNo);
                        case "floors" -> floors = number(value, lineNo);
                        default -> { /* σχόλιο */ }
                    }
                }
                continue;
            }
            String[] parts = line.split(",");
            if (parts.length != 3) {
                throw new IllegalArgumentException("Γραμμή " + lineNo + ": περιμένω 3 τιμές (time_s, source, destination)");
            }
            int time = number(parts[0], lineNo);
            if (time < 0) {
                throw new IllegalArgumentException("Γραμμή " + lineNo + ": αρνητικός χρόνος");
            }
            passengers.add(new Passenger(passengers.size() + 1, time, number(parts[1], lineNo), number(parts[2], lineNo)));
        }

        if (elevators == null || floors == null) {
            throw new IllegalArgumentException("Το σενάριο πρέπει να έχει '# elevators:' και '# floors:'");
        }
        passengers.sort(Comparator.comparingInt(Passenger::timeS));
        return new Scenario(name, elevators, floors, List.copyOf(passengers));
    }

    private static int number(String text, int lineNo) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Γραμμή " + lineNo + ": δεν είναι ακέραιος: '" + text.trim() + "'");
        }
    }
}

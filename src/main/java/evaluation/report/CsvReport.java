package evaluation.report;

import evaluation.conformance.CheckResult;
import evaluation.metrics.MetricColumn;
import evaluation.metrics.RunMetrics;
import evaluation.metrics.Summary;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Γράφει τα αποτελέσματα σε αρχείο CSV, ώστε να ανοίγουν σε Excel/LibreOffice και να μπαίνουν σε
 * γραφήματα. Διαχωριστικό το κόμμα, δεκαδικά με τελεία (Locale.ROOT), κωδικοποίηση UTF-8 με BOM
 * στην αρχή, ώστε το Excel να δείχνει σωστά τα ελληνικά.
 */
public final class CsvReport {

  /**
   * Byte Order Mark: χωρίς αυτό το Excel ανοίγει το UTF-8 ως Windows-1253/1252 και χαλάει τα
   * ελληνικά.
   */
  private static final String BOM = "\uFEFF";

  private CsvReport() {}

  /**
   * Μία γραμμή για κάθε εκτέλεση του σεναρίου και, από κάτω, γραμμές mean, stddev, min, max. Η
   * στήλη run έχει τον αριθμό της εκτέλεσης (1, 2, 3, ...) ή το όνομα της στατιστικής.
   */
  public static List<String> metricsLines(List<RunMetrics> runs) {
    List<String> lines = new ArrayList<>();
    List<String> header = new ArrayList<>(List.of("scenario", "run"));
    MetricColumn.ALL.forEach(c -> header.add(c.csvName()));
    header.add("per_elevator");
    lines.add(String.join(",", header));

    for (int i = 0; i < runs.size(); i++) {
      RunMetrics m = runs.get(i);
      List<String> row = new ArrayList<>(List.of(escape(m.scenario()), String.valueOf(i + 1)));
      MetricColumn.ALL.forEach(c -> row.add(number(c.of(m))));
      row.add(escape(perElevator(m.assignmentsPerElevator())));
      lines.add(String.join(",", row));
    }

    if (runs.isEmpty()) {
      return lines;
    }
    String scenario = escape(runs.get(0).scenario());
    List<Summary> summaries = MetricColumn.ALL.stream().map(c -> c.summarize(runs)).toList();
    addStatLine(lines, scenario, "mean", summaries, Summary::mean);
    addStatLine(lines, scenario, "stddev", summaries, Summary::stdDev);
    addStatLine(lines, scenario, "min", summaries, Summary::min);
    addStatLine(lines, scenario, "max", summaries, Summary::max);
    return lines;
  }

  /** Μία γραμμή για κάθε έλεγχο συμμόρφωσης: id, αν πέρασε, περιγραφή, και γιατί απέτυχε. */
  public static List<String> checkLines(List<CheckResult> results) {
    List<String> lines = new ArrayList<>();
    lines.add("id,passed,description,message");
    for (CheckResult r : results) {
      lines.add(
          String.join(
              ",",
              escape(r.id()),
              String.valueOf(r.passed()),
              escape(r.description()),
              escape(r.message())));
    }
    return lines;
  }

  /** Γράφει στο αρχείο τις γραμμές του {@link #metricsLines(List)}. */
  public static void writeMetrics(List<RunMetrics> runs, Path file) throws IOException {
    write(metricsLines(runs), file);
  }

  /** Γράφει στο αρχείο τις γραμμές του {@link #checkLines(List)}. */
  public static void writeChecks(List<CheckResult> results, Path file) throws IOException {
    write(checkLines(results), file);
  }

  private static void write(List<String> lines, Path file) throws IOException {
    Path parent = file.toAbsolutePath().getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    Files.writeString(
        file,
        BOM + String.join(System.lineSeparator(), lines) + System.lineSeparator(),
        StandardCharsets.UTF_8);
  }

  private static void addStatLine(
      List<String> lines,
      String scenario,
      String name,
      List<Summary> summaries,
      Function<Summary, Double> stat) {
    List<String> row = new ArrayList<>(List.of(scenario, name));
    summaries.forEach(s -> row.add(number(stat.apply(s))));
    row.add(""); // η κατανομή ανά ανελκυστήρα δεν έχει μέσο όρο
    lines.add(String.join(",", row));
  }

  /** Ακέραιοι χωρίς δεκαδικά, οι υπόλοιποι με 2 δεκαδικά. NaN (δεν υπάρχει τιμή) → κενό κελί. */
  static String number(double v) {
    if (Double.isNaN(v)) {
      return "";
    }
    if (v == Math.rint(v) && Math.abs(v) < 1e15) {
      return String.valueOf((long) v);
    }
    return String.format(Locale.ROOT, "%.2f", v);
  }

  /** {A=3, B=3} → "A=3 B=3" (χωρίς κόμμα, για να μη χρειάζονται εισαγωγικά). */
  private static String perElevator(Map<String, Integer> assignments) {
    return assignments.entrySet().stream()
        .map(e -> e.getKey() + "=" + e.getValue())
        .collect(Collectors.joining(" "));
  }

  /**
   * Κανόνας του CSV (RFC 4180): αν το κείμενο έχει κόμμα, εισαγωγικά ή αλλαγή γραμμής, μπαίνει σε
   * εισαγωγικά.
   */
  static String escape(String text) {
    if (text == null) {
      return "";
    }
    if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
      return "\"" + text.replace("\"", "\"\"") + "\"";
    }
    return text;
  }
}

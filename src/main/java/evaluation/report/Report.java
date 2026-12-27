package evaluation.report;

import evaluation.conformance.CheckResult;
import evaluation.metrics.MetricColumn;
import evaluation.metrics.RunMetrics;
import evaluation.metrics.Summary;
import java.io.PrintStream;
import java.util.List;
import java.util.Locale;

/** Τυπώνει τα αποτελέσματα σε ευανάγνωστη μορφή. */
public final class Report {

  private Report() {}

  public static void printChecks(List<CheckResult> results, PrintStream out) {
    out.println("TS · έλεγχος συμμόρφωσης με το api-specification.md");
    for (CheckResult r : results) {
      out.printf(
          "  %-6s %-4s %s%s%n",
          r.id(),
          r.passed() ? "OK" : "FAIL",
          r.description(),
          r.passed() ? "" : "  → " + r.message());
    }
    long passed = results.stream().filter(CheckResult::passed).count();
    out.printf("%d/%d έλεγχοι πέρασαν%n", passed, results.size());
  }

  /** Πόσα γεγονότα έστειλαν οι ανελκυστήρες στο POST /api/v1/evaluation/events. */
  public static void printEvents(int received, int rejected, PrintStream out) {
    out.printf("  γεγονότα ανελκυστήρων    %d (απορρίφθηκαν %d)%n", received, rejected);
    if (received == 0) {
      out.println("    ! δεν ήρθε κανένα γεγονός: στέλνουν οι ανελκυστήρες στη σωστή διεύθυνση;");
    }
  }

  /**
   * Τι παραλείφθηκε στην ελαστική λειτουργία (--lenient). Δεν τυπώνει τίποτα αν δεν υπάρχει κάτι.
   */
  public static void printWarnings(List<String> warnings, PrintStream out) {
    if (warnings.isEmpty()) {
      return;
    }
    out.println("  προειδοποιήσεις (--lenient): το σύστημα δεν ακολουθεί πλήρως το spec");
    for (String w : warnings) {
      out.println("    ! " + w);
    }
  }

  public static void printMetrics(RunMetrics m, PrintStream out) {
    out.println("TS · σενάριο " + m.scenario());
    out.printf(Locale.ROOT, "  επιβάτες                 %d%n", m.passengers());
    out.printf(Locale.ROOT, "  απορρίφθηκαν από τον CC  %d%n", m.rejectedRequests());
    out.printf(Locale.ROOT, "  δεν εξυπηρετήθηκαν       %d%n", m.unservedPassengers());
    out.printf(Locale.ROOT, "  μέση αναμονή             %.1f s%n", m.averageWaitSeconds());
    out.printf(Locale.ROOT, "  μέγιστη αναμονή          %.1f s%n", m.maxWaitSeconds());
    out.printf(Locale.ROOT, "  μέση διαδρομή            %.1f s%n", m.averageJourneySeconds());
    out.printf(Locale.ROOT, "  μέσος χρόνος απόκρισης   %.0f ms%n", m.averageApiLatencyMs());
    out.println("  ανά ανελκυστήρα          " + m.assignmentsPerElevator());
    if (m.reportedByCentral() != null) {
      var c = m.reportedByCentral();
      out.printf(
          "  CC λέει: αναμονή %d s (max %d s), διαδρομή %d s, απορρίψεις %d%n",
          c.averageWaitTimeSeconds(),
          c.maxWaitTimeSeconds(),
          c.averageJourneyTimeSeconds(),
          c.overloadedRejections());
    } else {
      out.println("  CC: δεν έδωσε metrics");
    }
  }

  /**
   * Προειδοποίηση για το --repeat: οι εκτελέσεις δεν είναι ανεξάρτητες αν ο CC δεν μηδενίζει τους
   * ανελκυστήρες με το PUT /central/config (π.χ. το σύστημα της ομάδας). Τότε η 2η και η 3η
   * ξεκινούν από όπου σταμάτησε η προηγούμενη. Δεν τυπώνει τίποτα για μία μόνο εκτέλεση.
   */
  public static void printRepeatWarning(int repeat, PrintStream out) {
    if (repeat <= 1) {
      return;
    }
    out.println(
        "  ! --repeat "
            + repeat
            + ": οι ανελκυστήρες δεν γυρίζουν στο ισόγειο ανάμεσα στις εκτελέσεις, εκτός αν το PUT"
            + " /central/config τους μηδενίζει (όπως στο σύστημα αναφοράς).");
    out.println(
        "    Αλλιώς η 2η και οι επόμενες ξεκινούν από άλλους ορόφους και ο μέσος όρος δεν"
            + " συγκρίνεται με μία καθαρή εκτέλεση.");
  }

  /**
   * Μέσος όρος πάνω σε πολλές εκτελέσεις του ίδιου σεναρίου, με τυπική απόκλιση και εύρος
   * (min–max). Στήλες χωρίς καμία τιμή (π.χ. ο CC δεν έδωσε metrics σε καμία εκτέλεση)
   * παραλείπονται.
   */
  public static void printSummary(List<RunMetrics> runs, PrintStream out) {
    if (runs.isEmpty()) {
      return;
    }
    out.println(
        "TS · σενάριο " + runs.get(0).scenario() + ": μέσος όρος " + runs.size() + " εκτελέσεων");
    for (MetricColumn c : MetricColumn.ALL) {
      Summary s = c.summarize(runs);
      if (s.count() == 0) {
        continue;
      }
      String unit = c.unit().isEmpty() ? "" : " " + c.unit();
      out.printf(
          Locale.ROOT,
          "  %-24s %.1f%s  (± %.1f, από %.1f έως %.1f)%n",
          c.label(),
          s.mean(),
          unit,
          s.stdDev(),
          s.min(),
          s.max());
    }
  }
}

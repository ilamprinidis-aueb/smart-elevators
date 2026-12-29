package evaluation.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import evaluation.api.CentralMetrics;
import evaluation.conformance.CheckResult;
import evaluation.metrics.RunMetrics;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.Test;

/** Ελέγχει το κείμενο που βλέπει ο χρήστης, γράφοντας στη μνήμη αντί για την οθόνη. */
public class ReportTest {

  @Test
  public void checksShowTheReasonOnlyForFailures() {
    List<CheckResult> results =
        List.of(
            CheckResult.pass("E1", "GET status"), CheckResult.fail("C5", "όροφος 999", "πήρα 200"));

    String text = print(out -> Report.printChecks(results, out));

    assertTrue(text, text.contains("E1     OK   GET status\n"));
    assertTrue(text, text.contains("C5     FAIL όροφος 999  → πήρα 200\n"));
    assertTrue(text, text.contains("1/2 έλεγχοι πέρασαν"));
  }

  @Test
  public void metricsUseADotForDecimals() {
    String text = print(out -> Report.printMetrics(metrics(null), out));

    assertTrue(text, text.contains("σενάριο team-demo"));
    assertTrue(text, text.contains("20.6 s"));
    assertTrue(text, text.contains("53.5 s"));
    assertTrue(text, text.contains("{A=3}"));
  }

  @Test
  public void metricsSayWhenCentralGaveNone() {
    String text = print(out -> Report.printMetrics(metrics(null), out));

    assertTrue(text, text.contains("CC: δεν έδωσε metrics"));
  }

  @Test
  public void metricsShowWhatCentralReported() {
    CentralMetrics reported = new CentralMetrics(21, 44, 54, 2);

    String text = print(out -> Report.printMetrics(metrics(reported), out));

    assertTrue(
        text, text.contains("CC λέει: αναμονή 21 s (max 54 s), διαδρομή 44 s, απορρίψεις 2"));
  }

  @Test
  public void eventsWarnOnlyWhenNoneArrived() {
    String none = print(out -> Report.printEvents(0, 0, out));
    String some = print(out -> Report.printEvents(12, 1, out));

    assertTrue(none, none.contains("δεν ήρθε κανένα γεγονός"));
    assertTrue(some, some.contains("12 (απορρίφθηκαν 1)"));
    assertFalse(some, some.contains("δεν ήρθε κανένα γεγονός"));
  }

  @Test
  public void warningsPrintNothingWhenEmpty() {
    assertEquals("", print(out -> Report.printWarnings(List.of(), out)));

    String text = print(out -> Report.printWarnings(List.of("λείπει το /status"), out));
    assertTrue(text, text.contains("! λείπει το /status"));
  }

  private static RunMetrics metrics(CentralMetrics reportedByCentral) {
    return new RunMetrics(
        "team-demo", 6, 0, 0, 20.6, 53.5, 43.7, 15, Map.of("A", 3), reportedByCentral);
  }

  /** Τρέχει μια εκτύπωση και επιστρέφει ό,τι γράφτηκε, με ίδιο τέλος γραμμής σε κάθε σύστημα. */
  @Test
  public void repeatWarnsThatElevatorsDoNotReturnToTheGroundFloor() {
    String text = print(out -> Report.printRepeatWarning(3, out));

    assertTrue(text, text.contains("--repeat 3"));
    assertTrue(text, text.contains("ισόγειο"));
  }

  @Test
  public void oneRunHasNoRepeatWarning() {
    assertEquals("", print(out -> Report.printRepeatWarning(1, out)));
  }

  private static String print(Consumer<PrintStream> action) {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
      action.accept(out);
    }
    return bytes.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
  }
}

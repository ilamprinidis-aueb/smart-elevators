package evaluation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import evaluation.config.RunConfig;
import evaluation.fake.FakeCentral;
import evaluation.fake.FakeElevator;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Το πρόγραμμα από άκρη σε άκρη: ορίσματα μέσα, κωδικός εξόδου, κείμενο και αρχείο CSV έξω. */
public class EvaluationMainTest {

  @Rule public final TemporaryFolder folder = new TemporaryFolder();

  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final ByteArrayOutputStream err = new ByteArrayOutputStream();

  private int run(String... args) throws Exception {
    return EvaluationMain.run(
        args,
        new PrintStream(out, true, StandardCharsets.UTF_8),
        new PrintStream(err, true, StandardCharsets.UTF_8));
  }

  /** Τρέχει ένα σενάριο 2 επιβατών, με όσα επιπλέον ορίσματα δώσουμε. */
  private int evaluate(FakeCentral cc, FakeElevator a, String... extra) throws Exception {
    Path scenario = folder.getRoot().toPath().resolve("mini.csv");
    Files.write(
        scenario, List.of("# name: mini", "# elevators: 1", "# floors: 10", "0, 0, 5", "0, 3, 0"));
    String[] base = {
      "--mode",
      "evaluate",
      "--scenario",
      scenario.toString(),
      "--poll",
      "20",
      "--timeout",
      "10",
      "--cc",
      cc.url(),
      "--elevators",
      "A=" + a.url()
    };
    return run(Stream.of(base, extra).flatMap(Stream::of).toArray(String[]::new));
  }

  /** Δεν χρειάζεται CC: το πρόγραμμα πρέπει να σταματήσει πριν του μιλήσει. */
  private int runScenarioFile(Path scenario) throws Exception {
    return run(
        "--mode", "evaluate", "--scenario", scenario.toString(), "--cc", "http://127.0.0.1:1");
  }

  private String out() {
    return out.toString(StandardCharsets.UTF_8);
  }

  private String err() {
    return err.toString(StandardCharsets.UTF_8);
  }

  @Test
  public void wrongArgumentsReturn2AndShowUsage() throws Exception {
    assertEquals(2, run("--mode", "conformance"));

    assertTrue(err(), err().contains("Λείπει το --cc"));
    assertTrue(err(), err().contains(RunConfig.USAGE));
    assertEquals("", out());
  }

  @Test
  public void conformanceReturns0WhenEveryCheckPasses() throws Exception {
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false)) {
      assertEquals(0, run("--cc", cc.url(), "--elevators", "A=" + a.url()));
    }

    assertTrue(out(), out().contains("10/10 έλεγχοι πέρασαν"));
    assertEquals("", err());
  }

  @Test
  public void conformanceReturns1WhenOneCheckFailsAndStillWritesTheCsv() throws Exception {
    Path csv = folder.getRoot().toPath().resolve("checks.csv");
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", true)) { // 500 αντί για 400 σε λάθος όροφο
      assertEquals(
          1, run("--cc", cc.url(), "--elevators", "A=" + a.url(), "--csv", csv.toString()));
    }

    assertTrue(out(), out().contains("9/10 έλεγχοι πέρασαν"));
    assertEquals(11, Files.readAllLines(csv).size()); // επικεφαλίδα και 10 έλεγχοι
  }

  @Test
  public void evaluateReturns0AndWritesOneRowForOneRun() throws Exception {
    Path csv = folder.getRoot().toPath().resolve("runs.csv");
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false)) {
      assertEquals(0, evaluate(cc, a, "--csv", csv.toString()));
    }

    assertTrue(out(), out().contains("TS · σενάριο mini"));
    assertTrue(out(), out().contains("{A=2}"));
    assertFalse(out(), out().contains("== εκτέλεση")); // μόνο όταν --repeat > 1
    assertTrue(out(), out().contains("Τα αποτελέσματα γράφτηκαν στο " + csv));
    assertTrue(Files.readAllLines(csv).get(1).startsWith("mini,1,2,0,0,"));
  }

  @Test
  public void repeatRunsTheScenarioAgainAndAddsStatistics() throws Exception {
    Path csv = folder.getRoot().toPath().resolve("runs.csv");
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false)) {
      assertEquals(0, evaluate(cc, a, "--repeat", "2", "--csv", csv.toString()));
    }

    assertTrue(out(), out().contains("== εκτέλεση 1/2"));
    assertTrue(out(), out().contains("== εκτέλεση 2/2"));
    List<String> lines = Files.readAllLines(csv);
    assertTrue(lines.get(2), lines.get(2).startsWith("mini,2,"));
    assertTrue(lines.get(3), lines.get(3).startsWith("mini,mean,"));
  }

  @Test
  public void evaluateReturns3WhenTheCentralSystemIsNotReady() throws Exception {
    Path csv = folder.getRoot().toPath().resolve("runs.csv");
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false, true)) { // χωρίς /status και /config
      assertEquals(3, evaluate(cc, a, "--csv", csv.toString()));
    }

    assertTrue(err(), err().contains("Το σενάριο δεν μπορεί να ξεκινήσει"));
    assertFalse(Files.exists(csv)); // καμία εκτέλεση δεν τελείωσε, άρα κανένα αρχείο
  }

  @Test
  public void missingScenarioFileReturns3WithClearMessage() throws Exception {
    Path missing = folder.getRoot().toPath().resolve("missing.csv");

    assertEquals(3, runScenarioFile(missing));

    assertTrue(err(), err().contains("Δεν υπάρχει το αρχείο σεναρίου: " + missing));
  }

  @Test
  public void brokenScenarioFileReturns3AndNamesTheLine() throws Exception {
    Path broken = folder.newFile("broken.csv").toPath();
    Files.write(broken, List.of("# elevators: 1", "# floors: 10", "0, 0"));

    assertEquals(3, runScenarioFile(broken));

    assertTrue(err(), err().contains(broken.toString()));
    assertTrue(err(), err().contains("Γραμμή 3"));
  }

  @Test
  public void lenientTurnsMissingEndpointsIntoWarnings() throws Exception {
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false, true)) {
      assertEquals(0, evaluate(cc, a, "--lenient"));
    }

    assertTrue(out(), out().contains("προειδοποιήσεις (--lenient)"));
    assertEquals("", err());
  }

  @Test
  public void listenReportsHowManyEventsArrived() throws Exception {
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false)) {
      assertEquals(0, evaluate(cc, a, "--listen", "0")); // 0 = οποιοδήποτε ελεύθερο port
    }

    assertTrue(out(), out().contains("γεγονότα ανελκυστήρων    0 (απορρίφθηκαν 0)"));
  }

  @Test
  public void saysWhichElevatorDoesNotAnswerWhileTheScenarioRuns() throws Exception {
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false)) {
      assertEquals(0, evaluate(cc, a, "--elevators", "A=http://127.0.0.1:1", "--timeout", "1"));
    }

    int notice = out().indexOf("! ο ανελκυστήρας A δεν δίνει κατάσταση");
    assertTrue(out(), notice >= 0 && notice < out().indexOf("TS · σενάριο mini"));
  }

  @Test
  public void unwritableCsvIsReportedButTheResultsAreStillPrinted() throws Exception {
    Path plainFile = folder.newFile("plain-file").toPath();
    try (FakeElevator a = new FakeElevator("A");
        FakeCentral cc = new FakeCentral(a, "A", false)) {
      assertEquals(0, evaluate(cc, a, "--csv", plainFile.resolve("runs.csv").toString()));
    }

    assertTrue(err(), err().contains("Δεν μπόρεσα να γράψω το"));
    assertTrue(out(), out().contains("TS · σενάριο mini"));
  }
}

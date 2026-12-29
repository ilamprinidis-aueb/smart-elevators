package evaluation;

import evaluation.client.CentralApi;
import evaluation.client.ElevatorApi;
import evaluation.client.HttpJson;
import evaluation.config.RunConfig;
import evaluation.conformance.CentralChecks;
import evaluation.conformance.Check;
import evaluation.conformance.CheckResult;
import evaluation.conformance.ConformanceSuite;
import evaluation.conformance.ElevatorChecks;
import evaluation.metrics.RunMetrics;
import evaluation.report.CsvReport;
import evaluation.report.Report;
import evaluation.run.ScenarioRunner;
import evaluation.scenario.Scenario;
import evaluation.scenario.ScenarioReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Σημείο εκκίνησης του Συστήματος Δοκιμών & Αξιολόγησης (TS). Παράδειγμα: java -jar
 * target/evaluation-system.jar --cc http://localhost:8080 --elevators A=http://localhost:8081
 */
public final class EvaluationMain {

  private EvaluationMain() {}

  public static void main(String[] args) throws Exception {
    System.exit(run(args, System.out, System.err));
  }

  /**
   * Όλη η λογική της main, χωρίς System.exit, ώστε να ελέγχεται με unit tests.
   *
   * @return κωδικός εξόδου: 0 όλα καλά, 1 απέτυχε έλεγχος, 2 λάθος ορίσματα, 3 το σενάριο δεν
   *     ξεκινά
   */
  static int run(String[] args, PrintStream out, PrintStream err) throws InterruptedException {
    RunConfig config;
    try {
      config = RunConfig.parse(args);
    } catch (IllegalArgumentException e) {
      err.println(e.getMessage());
      err.println(RunConfig.USAGE);
      return 2;
    }

    HttpJson http = new HttpJson();
    CentralApi central = new CentralApi(http, config.ccUrl());
    ElevatorApi elevators = new ElevatorApi(http, config.elevatorUrls());

    switch (config.mode()) {
      case CONFORMANCE -> {
        List<Check> checks = new ArrayList<>(CentralChecks.all(central));
        checks.addAll(ElevatorChecks.all(elevators));
        List<CheckResult> results = new ConformanceSuite(checks).runAll();
        Report.printChecks(results, out);
        if (config.csvFile() != null) {
          writeCsv(
              config.csvFile(), () -> CsvReport.writeChecks(results, config.csvFile()), out, err);
        }
        return results.stream().allMatch(CheckResult::passed) ? 0 : 1;
      }
      case EVALUATE -> {
        Scenario scenario;
        try {
          scenario = ScenarioReader.read(config.scenarioFile());
        } catch (NoSuchFileException e) {
          err.println("Δεν υπάρχει το αρχείο σεναρίου: " + config.scenarioFile());
          return 3;
        } catch (IOException | IllegalArgumentException e) {
          err.println("Λάθος στο σενάριο " + config.scenarioFile() + ": " + e.getMessage());
          return 3;
        }
        ScenarioRunner runner =
            new ScenarioRunner(
                central, elevators, config.pollIntervalMs(), config.timeout(), config.lenient());
        runner.notifyTo(message -> out.println("  ! " + message));
        if (config.listenPort() != null) {
          runner.listenOn(config.listenPort());
        }
        // Το ίδιο σενάριο τρέχει --repeat φορές· κάθε εκτέλεση μετριέται χωριστά και στο τέλος
        // βγαίνει μέσος όρος.
        List<RunMetrics> runs = new ArrayList<>();
        Report.printRepeatWarning(config.repeat(), out);
        for (int i = 1; i <= config.repeat(); i++) {
          if (config.repeat() > 1) {
            out.println("== εκτέλεση " + i + "/" + config.repeat());
          }
          RunMetrics metrics;
          try {
            metrics = runner.run(scenario);
          } catch (IllegalStateException e) {
            // Αναμενόμενο πρόβλημα του συστήματος που δοκιμάζουμε: καθαρό μήνυμα, όχι stack trace.
            err.println("Το σενάριο δεν μπορεί να ξεκινήσει: " + e.getMessage());
            saveRuns(config.csvFile(), runs, out, err); // κρατάμε όσες εκτελέσεις τελείωσαν
            return 3;
          }
          runs.add(metrics);
          Report.printMetrics(metrics, out);
          if (runner.listening()) {
            Report.printEvents(runner.eventsReceived(), runner.eventsRejected(), out);
          }
          Report.printWarnings(runner.warnings(), out);
        }
        if (runs.size() > 1) {
          Report.printSummary(runs, out);
        }
        saveRuns(config.csvFile(), runs, out, err);
      }
    }
    return 0;
  }

  private static void saveRuns(Path file, List<RunMetrics> runs, PrintStream out, PrintStream err) {
    if (file != null && !runs.isEmpty()) {
      writeCsv(file, () -> CsvReport.writeMetrics(runs, file), out, err);
    }
  }

  /**
   * Γράφει το CSV· αν αποτύχει (π.χ. δεν υπάρχει δικαίωμα εγγραφής) το λέει, αλλά τα αποτελέσματα
   * έχουν ήδη τυπωθεί.
   */
  private static void writeCsv(Path file, CsvWriter writer, PrintStream out, PrintStream err) {
    try {
      writer.write();
      out.println("Τα αποτελέσματα γράφτηκαν στο " + file);
    } catch (IOException e) {
      err.println("Δεν μπόρεσα να γράψω το " + file + ": " + e.getMessage());
    }
  }

  @FunctionalInterface
  private interface CsvWriter {
    void write() throws IOException;
  }
}

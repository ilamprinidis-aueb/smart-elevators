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
    RunConfig config;
    try {
      config = RunConfig.parse(args);
    } catch (IllegalArgumentException e) {
      System.err.println(e.getMessage());
      System.err.println(RunConfig.USAGE);
      System.exit(2);
      return;
    }

    HttpJson http = new HttpJson();
    CentralApi central = new CentralApi(http, config.ccUrl());
    ElevatorApi elevators = new ElevatorApi(http, config.elevatorUrls());

    switch (config.mode()) {
      case CONFORMANCE -> {
        List<Check> checks = new ArrayList<>(CentralChecks.all(central));
        checks.addAll(ElevatorChecks.all(elevators));
        List<CheckResult> results = new ConformanceSuite(checks).runAll();
        Report.printChecks(results, System.out);
        if (config.csvFile() != null) {
          writeCsv(config.csvFile(), () -> CsvReport.writeChecks(results, config.csvFile()));
        }
        System.exit(results.stream().allMatch(CheckResult::passed) ? 0 : 1);
      }
      case EVALUATE -> {
        Scenario scenario = ScenarioReader.read(config.scenarioFile());
        ScenarioRunner runner =
            new ScenarioRunner(
                central, elevators, config.pollIntervalMs(), config.timeout(), config.lenient());
        if (config.listenPort() != null) {
          runner.listenOn(config.listenPort());
        }
        // Το ίδιο σενάριο τρέχει --repeat φορές· κάθε εκτέλεση μετριέται χωριστά και στο τέλος
        // βγαίνει μέσος όρος.
        List<RunMetrics> runs = new ArrayList<>();
        Report.printRepeatWarning(config.repeat(), System.out);
        for (int i = 1; i <= config.repeat(); i++) {
          if (config.repeat() > 1) {
            System.out.println("== εκτέλεση " + i + "/" + config.repeat());
          }
          RunMetrics metrics;
          try {
            metrics = runner.run(scenario);
          } catch (IllegalStateException e) {
            // Αναμενόμενο πρόβλημα του συστήματος που δοκιμάζουμε: καθαρό μήνυμα, όχι stack trace.
            System.err.println("Το σενάριο δεν μπορεί να ξεκινήσει: " + e.getMessage());
            saveRuns(config.csvFile(), runs); // κρατάμε όσες εκτελέσεις πρόλαβαν να τελειώσουν
            System.exit(3);
            return;
          }
          runs.add(metrics);
          Report.printMetrics(metrics, System.out);
          if (runner.listening()) {
            Report.printEvents(runner.eventsReceived(), runner.eventsRejected(), System.out);
          }
          Report.printWarnings(runner.warnings(), System.out);
        }
        if (runs.size() > 1) {
          Report.printSummary(runs, System.out);
        }
        saveRuns(config.csvFile(), runs);
      }
    }
  }

  private static void saveRuns(Path file, List<RunMetrics> runs) {
    if (file != null && !runs.isEmpty()) {
      writeCsv(file, () -> CsvReport.writeMetrics(runs, file));
    }
  }

  /**
   * Γράφει το CSV· αν αποτύχει (π.χ. δεν υπάρχει δικαίωμα εγγραφής) το λέει, αλλά τα αποτελέσματα
   * έχουν ήδη τυπωθεί.
   */
  private static void writeCsv(Path file, CsvWriter writer) {
    try {
      writer.write();
      System.out.println("Τα αποτελέσματα γράφτηκαν στο " + file);
    } catch (IOException e) {
      System.err.println("Δεν μπόρεσα να γράψω το " + file + ": " + e.getMessage());
    }
  }

  @FunctionalInterface
  private interface CsvWriter {
    void write() throws IOException;
  }
}

package evaluation;

import java.util.ArrayList;
import java.util.List;

import evaluation.client.CentralApi;
import evaluation.client.ElevatorApi;
import evaluation.client.HttpJson;
import evaluation.conformance.CentralChecks;
import evaluation.conformance.Check;
import evaluation.conformance.CheckResult;
import evaluation.conformance.ConformanceSuite;
import evaluation.conformance.ElevatorChecks;
import evaluation.config.RunConfig;
import evaluation.metrics.RunMetrics;
import evaluation.report.Report;
import evaluation.run.ScenarioRunner;
import evaluation.scenario.Scenario;
import evaluation.scenario.ScenarioReader;

/**
 * Σημείο εκκίνησης του Συστήματος Δοκιμών & Αξιολόγησης (TS).
 * Παράδειγμα:
 *   java -jar target/evaluation-system.jar --cc http://localhost:8080 --elevators A=http://localhost:8081
 */
public final class EvaluationMain {

    private EvaluationMain() {
    }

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
                System.exit(results.stream().allMatch(CheckResult::passed) ? 0 : 1);
            }
            case EVALUATE -> {
                Scenario scenario = ScenarioReader.read(config.scenarioFile());
                RunMetrics metrics = new ScenarioRunner(central, elevators, config.pollIntervalMs(), config.timeout())
                        .run(scenario);
                Report.printMetrics(metrics, System.out);
            }
        }
    }
}

package evaluation.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import evaluation.api.CentralMetrics;
import evaluation.conformance.CheckResult;
import evaluation.metrics.RunMetrics;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.Test;

public class CsvReportTest {

  private static RunMetrics run(double avgWait, CentralMetrics cc) {
    return new RunMetrics(
        "up-peak", 6, 0, 0, avgWait, 30, 40, 12.5, new TreeMap<>(Map.of("A", 3, "B", 3)), cc);
  }

  @Test
  public void oneRowPerRunAndStatisticsBelow() {
    List<String> lines =
        CsvReport.metricsLines(
            List.of(
                run(10, new CentralMetrics(9, 20, 30, 0)),
                run(20, null), // σε αυτή την εκτέλεση ο CC δεν έδωσε metrics
                run(30, new CentralMetrics(11, 20, 30, 0))));

    assertEquals(
        "scenario,run,passengers,rejected,unserved,avg_wait_s,max_wait_s,avg_journey_s,"
            + "avg_api_latency_ms,cc_avg_wait_s,cc_max_wait_s,cc_avg_journey_s,cc_rejections,per_elevator",
        lines.get(0));
    assertEquals("up-peak,1,6,0,0,10,30,40,12.50,9,30,20,0,A=3 B=3", lines.get(1));
    assertEquals("up-peak,2,6,0,0,20,30,40,12.50,,,,,A=3 B=3", lines.get(2)); // κενά κελιά, όχι 0
    assertEquals("up-peak,mean,6,0,0,20,30,40,12.50,10,30,20,0,", lines.get(4));
    assertEquals("up-peak,stddev,0,0,0,10,0,0,0,1.41,0,0,0,", lines.get(5));
    assertTrue(lines.get(6).startsWith("up-peak,min,"));
    assertTrue(lines.get(7).startsWith("up-peak,max,"));
    assertEquals(8, lines.size());
  }

  @Test
  public void conformanceChecksWithCommasAreQuoted() {
    List<String> lines =
        CsvReport.checkLines(
            List.of(
                CheckResult.pass("C1", "GET /central/status → 200"),
                CheckResult.fail("C5", "όροφος 999 → 400", "απάντησε 200, ενώ περίμενα \"400\"")));

    assertEquals("id,passed,description,message", lines.get(0));
    assertEquals("C1,true,GET /central/status → 200,", lines.get(1));
    assertEquals(
        "C5,false,όροφος 999 → 400,\"απάντησε 200, ενώ περίμενα \"\"400\"\"\"", lines.get(2));
  }

  @Test
  public void writesAUtf8FileAndCreatesTheFolder() throws Exception {
    Path dir = Files.createTempDirectory("ts-csv");
    Path file = dir.resolve("results/up-peak.csv");

    CsvReport.writeMetrics(List.of(run(10, null)), file);

    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
    assertEquals(6, lines.size()); // επικεφαλίδα, 1 εκτέλεση, mean, stddev, min, max
    assertTrue(lines.get(0).startsWith("\uFEFFscenario,run,")); // BOM για το Excel
  }
}

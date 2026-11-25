package evaluation.metrics;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import evaluation.api.CentralMetrics;
import evaluation.run.Trip;

/** Υπολογίζει τα RunMetrics από τις διαδρομές. Καθαρή λογική, χωρίς δίκτυο: δοκιμάζεται εύκολα. */
public final class MetricsCalculator {

    private MetricsCalculator() {
    }

    public static RunMetrics compute(String scenario, List<Trip> trips, CentralMetrics fromCentral) {
        int rejected = 0;
        int unserved = 0;
        double waitSum = 0;
        double maxWait = 0;
        int boarded = 0;
        double journeySum = 0;
        int arrived = 0;
        double latencySum = 0;
        Map<String, Integer> perElevator = new TreeMap<>();

        for (Trip t : trips) {
            latencySum += t.latencyMs();
            if (!t.accepted()) {
                rejected++;
                continue;
            }
            perElevator.merge(t.assignedElevator(), 1, Integer::sum);
            if (t.boarded()) {
                double wait = (t.t1() - t.t0()) / 1000.0;
                waitSum += wait;
                maxWait = Math.max(maxWait, wait);
                boarded++;
            }
            if (t.arrived()) {
                journeySum += (t.t2() - t.t0()) / 1000.0;
                arrived++;
            } else {
                unserved++;
            }
        }

        return new RunMetrics(
                scenario,
                trips.size(),
                rejected,
                unserved,
                boarded == 0 ? 0 : waitSum / boarded,
                maxWait,
                arrived == 0 ? 0 : journeySum / arrived,
                trips.isEmpty() ? 0 : latencySum / trips.size(),
                perElevator,
                fromCentral);
    }
}

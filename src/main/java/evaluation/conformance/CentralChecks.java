package evaluation.conformance;

import evaluation.api.ApiResult;
import evaluation.api.CentralMetrics;
import evaluation.api.CentralStatus;
import evaluation.api.RideResponse;
import evaluation.client.CentralApi;
import java.util.List;
import java.util.Set;

/** Οι έλεγχοι C1–C7 για το Κεντρικό Σύστημα (βλ. docs/evaluation-system-design.md §3). */
public final class CentralChecks {

  private static final Set<String> CENTRAL_STATES =
      Set.of("OPERATIONAL", "EMERGENCY_STOP", "NO_POWER");

  private CentralChecks() {}

  public static List<Check> all(CentralApi cc) {
    return List.of(
        Check.of(
            "C1",
            "GET /central/status → 200 με έγκυρη κατάσταση",
            () -> {
              ApiResult<CentralStatus> r = cc.status();
              if (!r.isOk()) {
                return fail("C1", "GET /central/status", "περίμενα 200, " + got(r));
              }
              if (r.body() == null || !CENTRAL_STATES.contains(r.body().status())) {
                return fail("C1", "GET /central/status", "μη έγκυρο status: " + r.rawBody());
              }
              return CheckResult.pass("C1", "GET /central/status");
            }),
        Check.of(
            "C2",
            "PUT /central/config (4 ανελκυστήρες, 20 όροφοι) → 200",
            () -> expectCode("C2", "PUT /central/config", cc.configure(4, 20), 200)),
        Check.of(
            "C3",
            "PUT /central/config με 0 ανελκυστήρες → 400",
            () -> {
              // Ένα 400 μετράει μόνο αν το endpoint υπάρχει, δηλαδή αν δέχεται μια σωστή ρύθμιση.
              // Αλλιώς το 400 σημαίνει "δεν ξέρω αυτή τη διεύθυνση" και ο έλεγχος θα περνούσε κατά
              // λάθος.
              ApiResult<?> valid = cc.configure(4, 20);
              if (!valid.isOk()) {
                return fail(
                    "C3",
                    "PUT /central/config (0 ανελκυστήρες)",
                    "δεν κρίνεται: το /config δεν δέχεται ούτε σωστή ρύθμιση (" + got(valid) + ")");
              }
              return expectCode(
                  "C3", "PUT /central/config (0 ανελκυστήρες)", cc.configure(0, 20), 400);
            }),
        Check.of(
            "C4",
            "POST /central/requests 0→5 → 200 με assignedElevator",
            () -> {
              ApiResult<RideResponse> r = cc.requestRide(0, 5);
              if (!r.isOk()) {
                return fail("C4", "POST /central/requests", "περίμενα 200, " + got(r));
              }
              if (r.body() == null
                  || r.body().assignedElevator() == null
                  || r.body().assignedElevator().isBlank()) {
                return fail(
                    "C4", "POST /central/requests", "λείπει το assignedElevator: " + r.rawBody());
              }
              return CheckResult.pass("C4", "POST /central/requests");
            }),
        Check.of(
            "C5",
            "POST /central/requests με όροφο 999 → 400",
            () ->
                expectCode(
                    "C5", "POST /central/requests (όροφος 999)", cc.requestRide(0, 999), 400)),
        Check.of(
            "C6",
            "POST /central/requests με χαλασμένο JSON → 400",
            () ->
                expectCode(
                    "C6",
                    "POST /central/requests (χαλασμένο JSON)",
                    cc.requestRideRaw("{\"sourceFloor\": "),
                    400)),
        Check.of(
            "C7",
            "GET /central/metrics → 200 με 4 μη αρνητικά πεδία",
            () -> {
              ApiResult<CentralMetrics> r = cc.metrics();
              if (!r.isOk()) {
                return fail("C7", "GET /central/metrics", "περίμενα 200, " + got(r));
              }
              CentralMetrics m = r.body();
              if (m == null
                  || m.averageWaitTimeSeconds() < 0
                  || m.averageJourneyTimeSeconds() < 0
                  || m.maxWaitTimeSeconds() < 0
                  || m.overloadedRejections() < 0) {
                return fail("C7", "GET /central/metrics", "μη έγκυρα metrics: " + r.rawBody());
              }
              return CheckResult.pass("C7", "GET /central/metrics");
            }));
  }

  static CheckResult expectCode(String id, String what, ApiResult<?> r, int expected) {
    return r.httpCode() == expected
        ? CheckResult.pass(id, what)
        : fail(id, what, "περίμενα " + expected + ", " + got(r));
  }

  /** "ήρθε 404", ή "δεν απάντησε" όταν ο server δεν τρέχει. */
  static String got(ApiResult<?> r) {
    return r.httpCode() == -1 ? "δεν απάντησε (τρέχει ο server;)" : "ήρθε " + r.httpCode();
  }

  private static CheckResult fail(String id, String what, String why) {
    return CheckResult.fail(id, what, why);
  }
}

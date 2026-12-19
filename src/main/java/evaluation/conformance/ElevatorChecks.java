package evaluation.conformance;

import evaluation.api.ApiResult;
import evaluation.api.ElevatorStatus;
import evaluation.client.ElevatorApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Οι έλεγχοι E1–E3, για κάθε ανελκυστήρα (βλ. docs/evaluation-system-design.md §3). */
public final class ElevatorChecks {

  private static final List<String> STATUS_FIELDS =
      List.of(
          "elevatorId",
          "operatingState",
          "currentFloor",
          "direction",
          "doorState",
          "currentWeightKg",
          "nextStops");
  private static final Set<String> OPERATING =
      Set.of("NORMAL", "EMERGENCY_STOP", "FIRE_ALARM", "OVERLOADED");
  private static final Set<String> DIRECTIONS = Set.of("UP", "DOWN", "IDLE");
  private static final Set<String> DOORS = Set.of("CLOSE", "OPEN", "CLOSING", "OPENING");

  private ElevatorChecks() {}

  public static List<Check> all(ElevatorApi ec) {
    List<Check> checks = new ArrayList<>();
    for (String id : ec.ids()) {
      checks.add(
          Check.of(
              "E1-" + id,
              "GET /elevators/" + id + "/status → 200 με τα 7 πεδία",
              () -> statusCheck(ec, id)));
      checks.add(
          Check.of(
              "E2-" + id,
              "POST /elevators/" + id + "/stops (0→3) → 200",
              () ->
                  CentralChecks.expectCode(
                      "E2-" + id, "POST /elevators/" + id + "/stops", ec.addStop(id, 0, 3), 200)));
      checks.add(
          Check.of(
              "E3-" + id,
              "POST /elevators/" + id + "/stops (0→υπόγειο -1) → 200",
              () ->
                  CentralChecks.expectCode(
                      "E3-" + id,
                      "POST /elevators/" + id + "/stops (υπόγειο)",
                      ec.addStop(id, 0, -1),
                      200)));
    }
    return checks;
  }

  private static CheckResult statusCheck(ElevatorApi ec, String id) {
    String what = "GET /elevators/" + id + "/status";
    ApiResult<ElevatorStatus> r = ec.status(id);
    if (!r.isOk()) {
      return CheckResult.fail("E1-" + id, what, "περίμενα 200, " + CentralChecks.got(r));
    }
    for (String field : STATUS_FIELDS) {
      if (!r.rawBody().contains("\"" + field + "\"")) {
        return CheckResult.fail("E1-" + id, what, "λείπει το πεδίο " + field);
      }
    }
    ElevatorStatus s = r.body();
    if (s == null) {
      return CheckResult.fail("E1-" + id, what, "λάθος τύποι πεδίων: " + r.rawBody());
    }
    if (!id.equals(s.elevatorId())) {
      return CheckResult.fail("E1-" + id, what, "elevatorId = " + s.elevatorId());
    }
    if (!OPERATING.contains(s.operatingState())) {
      return CheckResult.fail("E1-" + id, what, "operatingState = " + s.operatingState());
    }
    if (!DIRECTIONS.contains(s.direction())) {
      return CheckResult.fail("E1-" + id, what, "direction = " + s.direction());
    }
    if (!DOORS.contains(s.doorState())) {
      return CheckResult.fail("E1-" + id, what, "doorState = " + s.doorState());
    }
    return CheckResult.pass("E1-" + id, what);
  }
}

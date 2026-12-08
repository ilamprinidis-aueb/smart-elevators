package evaluation.conformance;

import java.util.function.Supplier;

/** Ένας έλεγχος συμμόρφωσης με το spec. */
public interface Check {

  String id();

  String description();

  CheckResult run();

  /** Βολικός τρόπος να φτιάξουμε έλεγχο από μια lambda. */
  static Check of(String id, String description, Supplier<CheckResult> body) {
    return new Check() {
      public String id() {
        return id;
      }

      public String description() {
        return description;
      }

      public CheckResult run() {
        return body.get();
      }
    };
  }
}

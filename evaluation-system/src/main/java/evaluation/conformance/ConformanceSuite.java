package evaluation.conformance;

import java.util.ArrayList;
import java.util.List;

/** Τρέχει όλους τους ελέγχους, έναν-έναν, και μαζεύει τα αποτελέσματα. */
public class ConformanceSuite {

    private final List<Check> checks;

    public ConformanceSuite(List<Check> checks) {
        this.checks = List.copyOf(checks);
    }

    public List<CheckResult> runAll() {
        List<CheckResult> results = new ArrayList<>();
        for (Check check : checks) {
            try {
                results.add(check.run());
            } catch (RuntimeException e) {
                // Ένας έλεγχος που "σκάει" δεν πρέπει να σταματά τους υπόλοιπους.
                results.add(CheckResult.fail(check.id(), check.description(), "εξαίρεση: " + e.getMessage()));
            }
        }
        return results;
    }
}

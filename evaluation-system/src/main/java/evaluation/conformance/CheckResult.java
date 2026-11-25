package evaluation.conformance;

/** Το αποτέλεσμα ενός ελέγχου: πέρασε ή όχι, και γιατί. */
public record CheckResult(String id, String description, boolean passed, String message) {

    public static CheckResult pass(String id, String description) {
        return new CheckResult(id, description, true, "");
    }

    public static CheckResult fail(String id, String description, String why) {
        return new CheckResult(id, description, false, why);
    }
}

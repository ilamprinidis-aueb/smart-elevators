package evaluation.api;

/** Κάθε απάντηση της μορφής {"status": 200} (config, stops, message). */
public record StatusOnlyResponse(int status) {
}

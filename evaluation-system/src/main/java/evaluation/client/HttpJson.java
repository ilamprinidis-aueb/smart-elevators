package evaluation.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import evaluation.api.ApiResult;

/**
 * Η ΜΟΝΗ κλάση του TS που ξέρει HTTP και JSON.
 * Όλες οι υπόλοιπες δουλεύουν με Java records και ApiResult.
 */
public class HttpJson {

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final Duration requestTimeout;

    public HttpJson() {
        this(Duration.ofSeconds(5));
    }

    public HttpJson(Duration requestTimeout) {
        this.requestTimeout = requestTimeout;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        // Αγνοούμε έξτρα πεδία: μια ομάδα μπορεί να στέλνει περισσότερα από όσα λέει το spec.
        this.mapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public <T> ApiResult<T> get(String url, Class<T> type) {
        return send(HttpRequest.newBuilder(URI.create(url)).GET(), type);
    }

    public <T> ApiResult<T> post(String url, Object body, Class<T> type) {
        return send(withJson(url, "POST", toJson(body)), type);
    }

    public <T> ApiResult<T> put(String url, Object body, Class<T> type) {
        return send(withJson(url, "PUT", toJson(body)), type);
    }

    /** Στέλνει όποιο κείμενο του δώσουμε, ακόμα και χαλασμένο JSON (για τον έλεγχο συμμόρφωσης). */
    public ApiResult<String> postRaw(String url, String rawJson) {
        return send(withJson(url, "POST", rawJson), String.class);
    }

    private HttpRequest.Builder withJson(String url, String method, String json) {
        return HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json; charset=UTF-8")
                .method(method, HttpRequest.BodyPublishers.ofString(json));
    }

    private <T> ApiResult<T> send(HttpRequest.Builder builder, Class<T> type) {
        long start = System.nanoTime();
        try {
            HttpResponse<String> response = http.send(
                    builder.timeout(requestTimeout).build(), HttpResponse.BodyHandlers.ofString());
            long latencyMs = (System.nanoTime() - start) / 1_000_000;
            return new ApiResult<>(response.statusCode(), parse(response.body(), type), response.body(), latencyMs);
        } catch (IOException e) {
            long latencyMs = (System.nanoTime() - start) / 1_000_000;
            return new ApiResult<>(-1, null, "Δεν απάντησε: " + e.getMessage(), latencyMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ApiResult<>(-1, null, "Διακόπηκε", 0);
        }
    }

    private <T> T parse(String text, Class<T> type) {
        if (type == String.class) {
            return type.cast(text);
        }
        try {
            return mapper.readValue(text, type);
        } catch (IOException e) {
            return null; // το σώμα δεν ταιριάζει με το spec: το βλέπει ο έλεγχος συμμόρφωσης
        }
    }

    private String toJson(Object body) {
        try {
            return mapper.writeValueAsString(body);
        } catch (IOException e) {
            throw new IllegalArgumentException("Δεν μετατρέπεται σε JSON: " + body, e);
        }
    }
}

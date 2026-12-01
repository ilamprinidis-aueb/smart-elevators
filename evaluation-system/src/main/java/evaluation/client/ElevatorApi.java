package evaluation.client;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import evaluation.api.ApiResult;
import evaluation.api.ElevatorStatus;
import evaluation.api.StatusOnlyResponse;
import evaluation.api.StopRequest;

/** Μία μέθοδος για κάθε endpoint του ανελκυστήρα που χρειάζεται το TS (spec §3). */
public class ElevatorApi {

    private final HttpJson http;
    private final Map<String, String> baseUrls; // id → διεύθυνση, π.χ. "A" → "http://localhost:8081"

    public ElevatorApi(HttpJson http, Map<String, String> baseUrls) {
        this.http = http;
        // LinkedHashMap: κρατά τη σειρά που δόθηκαν (A, B, C…), ώστε και οι έλεγχοι να βγαίνουν με αυτή τη σειρά.
        this.baseUrls = Collections.unmodifiableMap(new LinkedHashMap<>(baseUrls));
    }

    public Set<String> ids() {
        return baseUrls.keySet();
    }

    public ApiResult<ElevatorStatus> status(String id) {
        return http.get(url(id) + "/status", ElevatorStatus.class);
    }

    public ApiResult<StatusOnlyResponse> addStop(String id, int sourceFloor, int destinationFloor) {
        return http.post(url(id) + "/stops", new StopRequest(sourceFloor, destinationFloor), StatusOnlyResponse.class);
    }

    private String url(String id) {
        String base = baseUrls.get(id);
        if (base == null) {
            throw new IllegalArgumentException("Άγνωστος ανελκυστήρας: " + id);
        }
        return base + "/api/v1/elevators/" + id;
    }
}

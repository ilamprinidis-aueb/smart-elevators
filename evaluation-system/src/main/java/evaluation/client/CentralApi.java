package evaluation.client;

import evaluation.api.ApiResult;
import evaluation.api.CentralMetrics;
import evaluation.api.CentralStatus;
import evaluation.api.ConfigRequest;
import evaluation.api.RideRequest;
import evaluation.api.RideResponse;
import evaluation.api.StatusOnlyResponse;

/** Μία μέθοδος για κάθε endpoint του Κεντρικού Συστήματος (spec §2). */
public class CentralApi {

    private final HttpJson http;
    private final String base;

    public CentralApi(HttpJson http, String ccUrl) {
        this.http = http;
        this.base = ccUrl + "/api/v1/central";
    }

    public ApiResult<CentralStatus> status() {
        return http.get(base + "/status", CentralStatus.class);
    }

    public ApiResult<StatusOnlyResponse> configure(int totalElevators, int totalFloors) {
        return http.put(base + "/config", new ConfigRequest(totalElevators, totalFloors), StatusOnlyResponse.class);
    }

    public ApiResult<RideResponse> requestRide(int sourceFloor, int destinationFloor) {
        return http.post(base + "/requests", new RideRequest(sourceFloor, destinationFloor), RideResponse.class);
    }

    public ApiResult<CentralMetrics> metrics() {
        return http.get(base + "/metrics", CentralMetrics.class);
    }

    /** Για τον έλεγχο συμμόρφωσης: στέλνει ακατέργαστο κείμενο στο /requests. */
    public ApiResult<String> requestRideRaw(String rawJson) {
        return http.postRaw(base + "/requests", rawJson);
    }
}

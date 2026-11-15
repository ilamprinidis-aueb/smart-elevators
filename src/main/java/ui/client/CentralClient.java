package ui.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import ui.model.RideRequestDto;
import ui.model.RideResponseDto;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class CentralClient {
    private final String centralBaseUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public CentralClient(String centralBaseUrl) {
        this.centralBaseUrl = centralBaseUrl;
        // Φτιάχνουμε τον HTTP Client με όριο αναμονής (timeout) 3 δευτερόλεπτα
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        // Το εργαλείο του Jackson που κάνει τη μετατροπή Java <-> JSON
        this.objectMapper = new ObjectMapper();
    }

    public RideResponseDto sendRideRequest(int sourceFloor, int destinationFloor) throws Exception {
        // 1. Δημιουργία του αντικειμένου με τα δεδομένα
        RideRequestDto payload = new RideRequestDto(sourceFloor, destinationFloor);
        
        // 2. Μετατροπή σε JSON string
        String requestJson = objectMapper.writeValueAsString(payload);

        // 3. Στήσιμο του HTTP POST αιτήματος
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(centralBaseUrl + "/api/v1/central/requests"))
                .timeout(Duration.ofSeconds(3))
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                .build();

        // 4. Αποστολή και λήψη της απάντησης
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        // 5. Έλεγχος αν πήγε καλά (200 OK) και επιστροφή του αποτελέσματος
        if (response.statusCode() == 200) {
            return objectMapper.readValue(response.body(), RideResponseDto.class);
        } else {
            throw new RuntimeException("Σφάλμα από το CC. HTTP Status: " + response.statusCode());
        }
    }
}
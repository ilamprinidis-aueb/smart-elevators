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
        // Όριο αναμονής 3 δευτ.
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        // Java <-> JSON
        this.objectMapper = new ObjectMapper();
    }

    public RideResponseDto sendRideRequest(int sourceFloor, int destinationFloor) throws Exception {

        RideRequestDto payload = new RideRequestDto(sourceFloor, destinationFloor);

        String requestJson = objectMapper.writeValueAsString(payload);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(centralBaseUrl + "/api/v1/central/requests"))
                .timeout(Duration.ofSeconds(3))
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 200) {
            return objectMapper.readValue(response.body(), RideResponseDto.class);
        } else {
            throw new RuntimeException("Σφάλμα από το CC. HTTP Status: " + response.statusCode());
        }
    } 

}
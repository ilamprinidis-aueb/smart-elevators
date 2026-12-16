package ui.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Ignore any unknown fields in the JSON to prevent error
@JsonIgnoreProperties(ignoreUnknown = true)
// Records were introduced in Java 14 (simpler way to store data without getters, setters, etc.)
public record RideRequestDto(int sourceFloor, int destinationFloor) {}

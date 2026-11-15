package ui.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Για να μην κάνει Crash το πρόγραμμα αγνοούμε άγνωστα στοιχεία (αν υπάρχουν) από το JSON
@JsonIgnoreProperties(ignoreUnknown = true)
// To record υπάρχει μόνο από την έκδοση 14 της java και μετά (μας γλιτώνει από setters, getters κτλπ)
public record RideRequestDto(int sourceFloor, int destinationFloor) {}
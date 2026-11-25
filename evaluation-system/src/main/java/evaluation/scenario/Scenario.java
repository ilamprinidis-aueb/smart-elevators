package evaluation.scenario;

import java.util.List;

/** Ένα ολόκληρο σενάριο: το κτίριο και οι επιβάτες με τη σειρά που εμφανίζονται. */
public record Scenario(String name, int elevators, int floors, List<Passenger> passengers) {
}

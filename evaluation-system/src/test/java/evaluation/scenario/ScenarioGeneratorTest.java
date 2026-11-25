package evaluation.scenario;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

public class ScenarioGeneratorTest {

    @Test
    public void sameSeedGivesTheSamePassengers() {
        assertEquals(ScenarioGenerator.upPeak(30, 60, 4, 20, 7).passengers(),
                ScenarioGenerator.upPeak(30, 60, 4, 20, 7).passengers());
        assertNotEquals(ScenarioGenerator.upPeak(30, 60, 4, 20, 7).passengers(),
                ScenarioGenerator.upPeak(30, 60, 4, 20, 8).passengers());
    }

    @Test
    public void upPeakStartsMostlyFromTheGroundFloor() {
        Scenario s = ScenarioGenerator.upPeak(200, 60, 4, 20, 1);
        long fromGround = s.passengers().stream().filter(p -> p.source() == 0).count();

        assertTrue("μόνο " + fromGround + "/200 από το ισόγειο", fromGround > 160);
    }

    @Test
    public void tripsAreValidAndSortedByTime() {
        Scenario s = ScenarioGenerator.interFloor(100, 30, 4, 10, 3);
        int previous = 0;
        for (Passenger p : s.passengers()) {
            assertTrue(p.timeS() >= previous && p.timeS() < 30);
            assertTrue(p.source() >= 0 && p.source() < 10 && p.destination() >= 0 && p.destination() < 10);
            assertNotEquals(p.source(), p.destination());
            previous = p.timeS();
        }
    }

    @Test
    public void writtenFileCanBeReadBack() throws Exception {
        Scenario original = ScenarioGenerator.downPeak(10, 20, 3, 12, 5);
        Path file = Files.createTempFile("scenario", ".csv");
        try {
            ScenarioGenerator.write(original, file);
            Scenario read = ScenarioReader.read(file);

            assertEquals(original.elevators(), read.elevators());
            assertEquals(original.floors(), read.floors());
            assertEquals(original.passengers(), read.passengers());
        } finally {
            Files.deleteIfExists(file);
        }
    }
}

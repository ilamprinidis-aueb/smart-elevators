package elevatorpackage.elevatorelements;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestCage {
    private Cage cage;
    private final double width = 1.7;
    private final double length = 2.0;
    private final double height = 2.4;

    @Before
    public void setup() {
        cage = new Cage(width, length, height);
    }

    @Test
    public void testConstructorAndGetters() {
        // Check that all dimensions are initialized properly
        Assert.assertEquals("failure - wrong width", width, cage.getWidth(), 0.001);
        Assert.assertEquals("failure - wrong length", length, cage.getLength(), 0.001);
        Assert.assertEquals("failure - wrong height", height, cage.getHeight(), 0.001);
    }
}
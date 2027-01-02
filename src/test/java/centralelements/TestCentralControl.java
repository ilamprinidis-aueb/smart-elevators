package centralelements;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestCentralControl {

    // Reset status automatically before each test
    @Before
    public void setUp() {
        CentralControl.getInstance().status = CentralControl.Status.OPERATIONAL;
    }

    @Test
    public void testGetInstanceIsNotNull() {
        // Checks that the singleton instance is created
        CentralControl instance = CentralControl.getInstance();
        Assert.assertNotNull(instance);
    }

    @Test
    public void testGetInstanceReturnsSameObject() {
        // Checks that calling getInstance() twice returns the exact same object
        CentralControl first = CentralControl.getInstance();
        CentralControl second = CentralControl.getInstance();
        Assert.assertSame(first, second);
    }

    @Test
    public void testDefaultStatusIsOperational() {
        // Checks that the initial status is OPERATIONAL
        CentralControl instance = CentralControl.getInstance();
        Assert.assertEquals(CentralControl.Status.OPERATIONAL, instance.status);
    }

    @Test
    public void testStatusEnumValues() {
        // Checks that all 3 Status enum values exist
        CentralControl.Status[] statuses = CentralControl.Status.values();
        Assert.assertEquals(3, statuses.length);
        Assert.assertEquals(CentralControl.Status.OPERATIONAL, statuses[0]);
        Assert.assertEquals(CentralControl.Status.EMERGENCY_STOP, statuses[1]);
        Assert.assertEquals(CentralControl.Status.NO_POWER, statuses[2]);
    }

    @Test
    public void testStatusCanBeChanged() {
        // Checks that status can be updated
        CentralControl instance = CentralControl.getInstance();
        instance.status = CentralControl.Status.EMERGENCY_STOP;
        Assert.assertEquals(CentralControl.Status.EMERGENCY_STOP, instance.status);
    }

    @Test
    public void testCallMeDoesNotThrow() {
        // Checks that callMe() runs without errors
        CentralControl.callMe();
    }
}

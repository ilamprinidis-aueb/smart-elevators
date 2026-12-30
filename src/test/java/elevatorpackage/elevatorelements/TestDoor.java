package elevatorpackage.elevatorelements;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestDoor {
  private Door door;

  @Before
  public void setup() {
    door = new Door(2, 2);
  }

  @Test
  public void testInitialDoorStatus() {
    // Door should be closed when first created
    Assert.assertEquals(
        "failure - initial door status should be CLOSE",
        Door.DoorStatus.CLOSE,
        door.getDoorStatus());
  }

  @Test
  public void testSetAndGetDoorStatus() {
    // Test changing through all door states
    door.setDoorStatus(Door.DoorStatus.OPENING);
    Assert.assertEquals(
        "failure - door status should be OPENING", Door.DoorStatus.OPENING, door.getDoorStatus());

    door.setDoorStatus(Door.DoorStatus.OPEN);
    Assert.assertEquals(
        "failure - door status should be OPEN", Door.DoorStatus.OPEN, door.getDoorStatus());

    door.setDoorStatus(Door.DoorStatus.CLOSING);
    Assert.assertEquals(
        "failure - door status should be CLOSING", Door.DoorStatus.CLOSING, door.getDoorStatus());

    door.setDoorStatus(Door.DoorStatus.CLOSE);
    Assert.assertEquals(
        "failure - door status should be CLOSE", Door.DoorStatus.CLOSE, door.getDoorStatus());
  }
}

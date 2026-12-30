package elevatorpackage.elevatorelements;

import org.junit.Assert;
import org.junit.Test;

public class TestElevatorPosition {

  @Test
  public void constructorSetsStartingPosition() {
    ElevatorPosition position = new ElevatorPosition(12.5);

    Assert.assertEquals(12.5, position.getPosition(), 1e-9);
  }

  @Test
  public void changePositionAddsPositiveAndNegativeDistances() {
    ElevatorPosition position = new ElevatorPosition(10.0);

    position.changePosition(5.5);
    Assert.assertEquals(15.5, position.getPosition(), 1e-9);

    position.changePosition(-3.25);
    Assert.assertEquals(12.25, position.getPosition(), 1e-9);
  }

  @Test
  public void setPositionOverwritesCurrentPosition() {
    ElevatorPosition position = new ElevatorPosition(0.0);

    position.setPosition(42.0);
    Assert.assertEquals(42.0, position.getPosition(), 1e-9);
  }
}

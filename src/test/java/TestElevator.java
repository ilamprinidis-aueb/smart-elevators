import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import elevatorelements.Door.DoorStatus;

public class TestElevator {
    private final double SandardHeight=2.4;
    private final double StandardWidth=1.7;
    private final double StandardLength=2;
    private final double StandardSpeed=2.0;

    @Before
    public void setup() {
        Elevator.index = 0;
        Elevator.oneSecond=10;
    }
    @Test
    public void testConstructorAndStartingState(){
        Elevator dElevator=new Elevator(StandardWidth, StandardLength, SandardHeight, StandardSpeed);
        Assert.assertTrue("failure:starting floor is not 0", dElevator.getFloor()==0);
        Assert.assertTrue("failure:starting direction not right", dElevator.getDirection()==Elevator.Direction.IDLE);
        Assert.assertTrue("failure:starting operating state not right", dElevator.getOperatingState()==Elevator.OperatingState.NORMAL);
        Elevator d2Elevator=new Elevator(StandardWidth, StandardLength, SandardHeight, StandardSpeed);
        Elevator d3Elevator=new Elevator(StandardWidth, StandardLength, SandardHeight, StandardSpeed);
        Assert.assertTrue("failure:not right ID", dElevator.getElevatorID()=='A');
        Assert.assertTrue("failure:not right ID", d2Elevator.getElevatorID()=='B');
        Assert.assertTrue("failure:not right ID", d3Elevator.getElevatorID()=='C');
        Assert.assertTrue("failure:starting door not close", dElevator.getDoorStatus()==DoorStatus.CLOSE);
    }
    @Test
    public void testMoveUpDown(){
        Elevator dElevator=new Elevator(StandardWidth, StandardLength, SandardHeight, StandardSpeed);
        for (int i=0;i<10;i++){
            dElevator.moveTowards(1);
        }
        Assert.assertTrue("failure:moving up has a problem", dElevator.getFloor()==1);
        for (int i=0;i<10;i++){
            dElevator.moveTowards(-1);
        }
        Assert.assertTrue("failure:moving down has a problem", dElevator.getFloor()==0);
    }
    @Test
    public void testReachDestination(){
        Elevator dElevator=new Elevator(StandardWidth, StandardLength, SandardHeight, StandardSpeed);
        for (int i=0;i<21;i++){
            dElevator.moveTowards(1);
        }
        dElevator.reachedDestination();
        Assert.assertTrue("failure:problem with reachedDestination", dElevator.getTargetFloor()==Integer.MAX_VALUE);
        Assert.assertTrue("failure:problem with reachedDestination", dElevator.getDirection()==Elevator.Direction.IDLE);
        Assert.assertTrue("failure:problem with reachedDestination", dElevator.getAltitude()==dElevator.getTargetFloor()*dElevator.heightBetweenFloors);
    }
}

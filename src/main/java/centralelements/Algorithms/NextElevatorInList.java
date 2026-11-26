package centralelements.Algorithms;

import centralelements.DispatchAlgorithm;

public class NextElevatorInList extends DispatchAlgorithm{
    int currentElevator = 0;
    
    @Override 
    protected String decider(int from, int to){
        if(elevatorIds.isEmpty()) {
            return null;
        }
        currentElevator %= elevatorIds.size();
        return elevatorIds.get(currentElevator++);
    }
}
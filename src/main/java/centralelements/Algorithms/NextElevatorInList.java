package centralelements.Algorithms;

import centralelements.DispatchAlgorithm;

/**
 * 
 * NextElevatorInList
 * Dispatch Algorithm that dispatches elevators in the order of when they were registered.
 * Used mostly for test purposes.
 */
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
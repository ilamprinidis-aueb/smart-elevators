package centralelements;
import java.util.LinkedList;

public abstract class DispatchAlgorithm {
    private ElevatorClient elevatorClient ;
    protected final LinkedList<String> elevatorIds = new LinkedList<>();

    public void setElevatorClient(ElevatorClient ec){
        elevatorClient = ec;
    }
    
    //the Interrupted Exception is thrown by a interrupted elevator server
    public String addRequest(int from, int to) throws InterruptedException{ 
        String assignee=decider(from, to);
        if (elevatorClient != null) {
            if(assignee == null) {
                System.out.println("No elevator in the system");
            }
            else {
                elevatorClient.sendRequest(assignee, from, to);
            }    
        } else { //Nullable for tests
            System.out.println("No elevator client assigned");
        }
        return assignee;        
    }

    protected abstract String decider(int from, int to);

    public void registerElevator(String elevatorId) {
        System.out.println("add elevator " + elevatorId);
        elevatorIds.add(elevatorId);
    }

    public void unregisterElevator(String elevatorId) {
        System.out.println("remove elevator " + elevatorId);
        elevatorIds.remove(elevatorId);
    }

    public LinkedList<String> getRegisteredElevators() {
        return elevatorIds;
    }
}

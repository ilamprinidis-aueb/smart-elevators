package centralelements;


public abstract class DispatchAlgorithm {
    private ElevatorClient elevatorClient ;

    public void setElevatorClient(ElevatorClient ec){
        elevatorClient = ec;
    }
    
    //the Interrupted Exception is thrown by a interrupted elevator server
    public String addRequest(int from, int to) throws InterruptedException{ 
        String assignee=decider(from, to);
        if (elevatorClient != null) {
            elevatorClient.sendRequest(assignee, from, to);
        } else { //Nullable for tests
            System.out.println("No elevator client assigned");
        }
        return assignee;        
    }

    protected abstract String decider(int from, int to);
}

package centralelements;


public abstract class DispatchAlgorithm {
    private ElevatorClient elevatorClient ;

    public void setElevatorClient(ElevatorClient ec){
        elevatorClient = ec;
    }
    
    //the Interrupted Exception is thrown by a interrupted elevator server
    public String addRequest(int from, int to) throws InterruptedException{ 
        String assignee=decider(from, to);
        elevatorClient.sendRequest(assignee, to);
        return assignee;        
    }

    protected abstract String decider(int from, int to);
}

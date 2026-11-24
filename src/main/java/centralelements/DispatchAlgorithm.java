package centralelements;

import java.util.ArrayList;

public abstract class DispatchAlgorithm {
    private record Request(int from, int to) {};
    private ArrayList<Request> requestList = new ArrayList<>();
    private ElevatorClient elevatorClient ;

    public void setElevatorClient(ElevatorClient ec){
        elevatorClient = ec;
    }

    public String addRequest(int from, int to) {
        String assignee=decider(from, to);
        elevatorClient.
        return assignee;
    }



    protected abstract String decider(int from, int to);
}

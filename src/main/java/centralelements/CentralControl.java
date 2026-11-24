package centralelements ;

import java.io.IOException;

//Singleton
public class CentralControl {
    private static final CentralControl instance = new CentralControl();
    private DispatchServer dispatchServer = new DispatchServer(8080);
    private DispatchAlgorithm dispatchAlgorithm = new GreedyDispatch();
    private ElevatorClient elevatorClient = new ElevatorClient();
   
    DispatchServer.setAlgorithm(dispatchAlgorithm);
    DispatchAlgorithm.setClient(ElelvatorClient);
    
    {
        try {
            dispatchServer.start();
        }
        catch (IOException e) {
            
        }
    }

    /** Return the single instance  */
    public static CentralControl getInstance() {
        return instance;
    }


    /** Supress public default constructor to assure non-instantiation */
    private CentralControl() {
        // Never invoked from outside the class
    }

    public static enum Status {
        OPERATIONAL,
        EMERGENCY_STOP,
        NO_POWER
    };
    public Status status = Status.OPERATIONAL;

}

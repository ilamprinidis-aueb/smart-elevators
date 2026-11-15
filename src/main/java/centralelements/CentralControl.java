package centralelements ;

//Singleton
public class CentralControl {
    private static final CentralControl instance = new CentralControl();
    private ElevatorClient elevatorClient = new ElevatorClient();
    private DispatchServer dispatchServer = new DispatchServer();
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

    private ELEVATOR_NUMBER;

}

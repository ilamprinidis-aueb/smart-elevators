
public class CentralControl {
    public static enum Status {
        OPERATIONAL,
        EMERGENCY_STOP,
        NO_POWER
    };

    public Status status = Status.OPERATIONAL;

}
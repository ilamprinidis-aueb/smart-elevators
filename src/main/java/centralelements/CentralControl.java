package centralelements;

import centralelements.Algorithms.*;
import java.io.IOException;

// Singleton
public class CentralControl {
  private static final CentralControl instance = new CentralControl();

  private CentralServer centralServer = new CentralServer(8080, BuildingConfig.MIN_FLOOR, BuildingConfig.MAX_FLOOR);
  private ElevatorClient elevatorClient = new ElevatorClient();
  private DispatchAlgorithm dispatchAlgorithm = new CostEfficientDispatch();

  {
    centralServer.setDispatchAlgorithm(dispatchAlgorithm);
    dispatchAlgorithm.setElevatorClient(elevatorClient);
    try {
      centralServer.start();
      System.out.println("Singleton Command Center Deployed");
    } catch (IOException e) {
      System.out.println(e.getMessage());
    }
  }

  public static void main(String[] args) {
    CentralControl.getInstance().startHealthCheck();
  }

  /** Return the single instance */
  public static CentralControl getInstance() {
    return instance;
  }

  public static void callMe() {
    return;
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

  private void startHealthCheck() {
    new Thread(
            () -> {
              while (true) {
                try {
                  Thread.sleep(2500);
                  for (String elevatorId : dispatchAlgorithm.getRegisteredElevators()) {
                    if (!elevatorClient.isAlive(elevatorId)) {
                      System.out.println(
                          "Elevator " + elevatorId + " stopped responding -> unregistering");
                      dispatchAlgorithm.unregisterElevator(elevatorId);
                    }
                  }
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                  break;
                }
              }
            })
        .start();
  }
}

package centralelements;

import centralelements.Algorithms.*;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Singleton
public class CentralControl {
  private static final CentralControl instance = new CentralControl();

  private CentralServer centralServer = new CentralServer(8080);
  private ElevatorClient elevatorClient = new ElevatorClient();
  private DispatchAlgorithm dispatchAlgorithm = new CostEfficientDispatch();
  private SystemState systemState = new SystemState();

  // How often the elevators are polled (for health check and metrics)
  private static final int POLL_INTERVAL_MS = 500;
  // Consecutive failed polls before an elevator is considered dead (5 x 500ms = 2.5s)
  private static final int MAX_FAILED_POLLS = 5;

  {
    centralServer.setDispatchAlgorithm(dispatchAlgorithm);
    centralServer.setSystemState(systemState);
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

  public SystemState getSystemState() {
    return systemState;
  }

  /**
   * Polls every registered elevator for its current floor. The floor feeds the metrics (wait and
   * journey times); an elevator that does not answer for MAX_FAILED_POLLS polls in a row is
   * unregistered.
   */
  private void startHealthCheck() {
    Map<String, Integer> failedPolls = new HashMap<>();
    new Thread(
            () -> {
              while (true) {
                try {
                  Thread.sleep(POLL_INTERVAL_MS);
                  // copy, because the registration handler may change the list meanwhile
                  for (String elevatorId :
                      List.copyOf(dispatchAlgorithm.getRegisteredElevators())) {
                    Integer floor = elevatorClient.getCurrentFloor(elevatorId);
                    if (floor != null) {
                      failedPolls.remove(elevatorId);
                      systemState.getMetrics().elevatorAt(elevatorId, floor);
                    } else if (failedPolls.merge(elevatorId, 1, Integer::sum) >= MAX_FAILED_POLLS) {
                      System.out.println(
                          "Elevator " + elevatorId + " stopped responding -> unregistering");
                      failedPolls.remove(elevatorId);
                      systemState.getMetrics().elevatorRemoved(elevatorId);
                      try {
                        dispatchAlgorithm.unregisterElevator(elevatorId);
                      } catch (java.util.NoSuchElementException e) {
                        // already unregistered through the REST endpoint
                      }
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

package centralelements;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * DispatchAlgorithm Abstract class implementing all the basic work a dispath algorithm should do.
 * Leaves up for implementaation the method to decide which elevator serves which request. Override
 * the decider method to implement a new algorithm.
 */
public abstract class DispatchAlgorithm {
  protected ElevatorClient elevatorClient;
  protected final CopyOnWriteArrayList<String> elevatorIds = new CopyOnWriteArrayList<>();

  public void setElevatorClient(ElevatorClient ec) {
    elevatorClient = ec;
  }

  // the Interrupted Exception is thrown by a interrupted elevator server
  public String addRequest(int from, int to) throws InterruptedException {
    String assignee = decider(from, to);
    if (assignee == null) {
      System.out.println("No elevator available");
    } else if (elevatorClient == null) { // for tests
      System.out.println("No elevator client assigned");
    } else if (!elevatorClient.sendRequest(assignee, from, to)) {
      return null;
    }
    return assignee;
  }

  protected abstract String decider(int from, int to);

  public void registerElevator(String elevatorId) {
    System.out.println("add elevator " + elevatorId);
    elevatorIds.add(elevatorId);
  }

  public void unregisterElevator(String elevatorId) throws NoSuchElementException {
    if (elevatorIds.contains(elevatorId)) {
      elevatorIds.remove(elevatorId);
    } else {
      throw new NoSuchElementException();
    }
    System.out.println("remove elevator " + elevatorId);
  }

  public List<String> getRegisteredElevators() {
    return elevatorIds;
  }
}

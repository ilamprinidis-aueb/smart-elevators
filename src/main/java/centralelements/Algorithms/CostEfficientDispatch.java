package centralelements.Algorithms;

import centralelements.DispatchAlgorithm;

public class CostEfficientDispatch extends DispatchAlgorithm {
  @Override
  protected String decider(int from, int to) {
    long minCost = Long.MAX_VALUE;
    String bestElevatorID = null;
    for (String id : elevatorIds) {
      long cost = Long.MAX_VALUE;
      try {
        cost = elevatorClient.checkRequestCost(id, from, to);
      } catch (InterruptedException e) {
        System.out.println(e);
      }
      if(cost == Long.MAX_VALUE) {
        continue;
      }
      if (cost < minCost) {
        minCost = cost;
        bestElevatorID = id;
      }
    }

    return bestElevatorID;
  }
}

package centralelements.Algorithms;

import centralelements.DispatchAlgorithm;

/**
 * !! NOT IMPLEMENTED GreedyDispatch Dispatch Algorithm that always dispatches the elevator with the
 * fewest requests
 */

// TODO Implement greedy dispatch
public class GreedyDispatch extends DispatchAlgorithm {
  @Override
  protected String decider(int from, int to) {
    return "A";
  }
}

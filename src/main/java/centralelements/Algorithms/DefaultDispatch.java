package centralelements.Algorithms;

import centralelements.DispatchAlgorithm;


/**
 * 
 * DefaultDispatch
 * Default Dispatch Algorithm that always dispatches elevator A
 */
public class DefaultDispatch extends DispatchAlgorithm{
    @Override 
    protected String decider(int from, int to){
        return "A";
    }
}
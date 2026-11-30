package centralelements.Algorithms;

import centralelements.DispatchAlgorithm;

public class DefaultDispatch extends DispatchAlgorithm{
    @Override 
    protected String decider(int from, int to){
        return "A";
    }
}
package datastructures;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestQueue {
    private Queue<Integer> queue;
    private static final int CUSTOM_CAPACITY = 3;
    private final int firstElement = 10;
    private final int secondElement = 20;
    private final int thirdElement = 30;
    //First we set random test variables
    @Before
    public void setup() {
        queue = new Queue<Integer>(CUSTOM_CAPACITY);
    }
    //this method cleans queue by producing a small new one(professor's notes)
    @Test
    public void testConstructorsAndEmpty() {
        Queue<Integer> defaultQueue = new Queue<Integer>();
        Assert.assertTrue("failure - default queue should be empty", defaultQueue.empty());
        Assert.assertNull("failure - front of empty queue should be null", defaultQueue.front());
        Assert.assertTrue("failure - custom queue should be empty", queue.empty());
        Assert.assertNull("failure - front of empty custom queue should be null", queue.front());
    }
    //this method tests both constructors for  empty and front null beggining
    @Test
    public void testPushAndFront() {
        queue.push(firstElement);
        Assert.assertFalse("failure - queue should not be empty", queue.empty());
        Assert.assertEquals("failure - wrong front element", (Integer) firstElement, queue.front());
        queue.push(secondElement);
        Assert.assertEquals("failure - front should still be firstElement", (Integer) firstElement, queue.front());
    }
    //here we test push method with two pushes
    @Test
    public void testPushAndPop() {
        queue.push(firstElement);
        queue.push(secondElement);
        queue.pop();
        Assert.assertEquals("failure - wrong front after pop", (Integer) secondElement, queue.front());
        queue.pop();
        Assert.assertTrue("failure - queue should be empty", queue.empty());
        Assert.assertNull("failure - front should be null when empty", queue.front());
    }
    //test normal work of FIFO push pop
    @Test
    public void testCircularWrapAround() {
        //we push three elemends, front is position 0
        queue.push(firstElement);
        queue.push(secondElement);
        queue.push(thirdElement);
        // pop two elements and front points at poisition 2
        queue.pop();
        queue.pop();
        Assert.assertEquals("failure - wrong front", (Integer) thirdElement, queue.front());
        //we add two elements at position 0 and 1 ( capasity is 3 so we have completed the cycle)
        final int fourthElement = 40;
        final int fifthElement = 50;
        queue.push(fourthElement);
        queue.push(fifthElement);
        // we gradually empty the queue and check if the elements are the right ones
        queue.pop();
        Assert.assertEquals("failure - wrong front after wrap-around", (Integer) fourthElement, queue.front());
        queue.pop();
        Assert.assertEquals("failure - wrong front", (Integer) fifthElement, queue.front());
        queue.pop();
        Assert.assertTrue("failure - queue should be empty", queue.empty());
    }
    //this three last tests brings out ecxeptions at empty pop, full push and invalid array size input
    @Test(expected = IllegalStateException.class)
    public void testPopOnEmptyQueue() {
        queue.pop();
    }
    @Test(expected = IllegalStateException.class)
    public void testPushOnFullQueue() {
        queue.push(firstElement);
        queue.push(secondElement);
        queue.push(thirdElement);
        queue.push(999);
    }
    @Test(expected = NegativeArraySizeException.class)
    public void testNegativeCapacity() {
        new Queue<Integer>(-1);
    }
}
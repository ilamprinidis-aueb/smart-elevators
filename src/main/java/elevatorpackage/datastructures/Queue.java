package elevatorpackage.datastructures;

/**
 * 
 * Queue
 * @param <T>
 * Custom thread-safe queue
 */
public class Queue<T> {
    private static final int STANDARD_MAX_N = 1000; //if the MAX_N of queue is not specified
    private final int MAX_N;
    private T[] ar;
    private volatile int first, last, counter;
    //first -> the index of the front object
    //last -> the index of the last object
    //counter -> how many objects the queue stores
    //the queue works using a cyclic array

    //How it works:
    //We suppose the following actions are eligible(the queue is not full or empty accordingly)
    //each time someone pushes an object, the last goes to the right by one
    //each time someone pop and object, the first goes to the right by one
    //if the last or first become larger than MAX_N, then they go back to 0
    //This can be done simply by last %= MAX_N and first %= MAX_N
    //if last is smaller then nothing happens, if it becomes bigger then it starts back at 0
    //------------------------------EXAMPLE-------------------------------------------------
    //Suppose first is 5, and last is 999. MAX_N = STADARD_MAX_N = 1000
    //push(Object) -> ar[999] stores the object and then last becomes 1000
    //last %= 1000 -> last now becomes 0
    //so the next push will store the object at the position 0, then at 1, 2 until 4 
    //These positions are free cause the front is at index 5 
    //If queue was full then it would throw an exception
    //The same goes with first variable

    public Queue() { 
        this(STANDARD_MAX_N);
        //if the MAX_N is not specified then the program calls the constructor with STANDARD_MAX_N
    }

    @SuppressWarnings("unchecked")
    public Queue(int customMAX_N) {
        this.MAX_N = customMAX_N;
        this.ar = (T[]) new Object[this.MAX_N];
        this.first = 0;
        this.last = 0;
        this.counter = 0;
    }

    public synchronized void push(T n) {
        if(counter == MAX_N) { //the queue is full
            throw new IllegalStateException("The queue is full");
        }
        ar[last++] = n;
        last %= MAX_N;
        counter++; //an object was added
    }

    public synchronized void pop() {
        if (counter == 0) { //the queue is empty
            throw new IllegalStateException("The queue is empty");
        }
        ar[first++] = null;
        first %= MAX_N;
        counter--; //an object was removed
    }

    public synchronized T front() {
        if(counter != 0) { //the queue isn't empty
            return (T) ar[first];
        }
        return null;
    }

    public synchronized boolean empty() {
        return counter == 0;
    }
}
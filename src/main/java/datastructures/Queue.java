package datastructures;

public class Queue<T> {
    private static final int STANDARD_MAX_N = 1000;
    private final int MAX_N;
    private T[] ar;
    private int first, last, counter;

    @SuppressWarnings("unchecked")
    public Queue() {
        this(STANDARD_MAX_N);
    }

    @SuppressWarnings("unchecked")
    public Queue(int customMAX_N) {
        this.MAX_N = customMAX_N;
        this.ar = (T[]) new Object[this.MAX_N];
        this.first = 0;
        this.last = 0;
        this.counter = 0;
    }

    public void push(T n) {
        if(counter == MAX_N) {
            throw new IllegalStateException("The queue is full");
        }
        ar[last++] = n;
        last %= MAX_N;
        counter++;
    }

    public void pop() {
        if (counter == 0) {
            throw new IllegalStateException("The queue is empty");
        }
        ar[first++] = null;
        first %= MAX_N;
        counter--;
    }

    public T front() {
        if(counter != 0) {
            return (T) ar[first];
        }
        return null;
    }

    public boolean empty() {
        return counter == 0;
    }
}
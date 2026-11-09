# How we created the Elevator system and how we used AI(gemini)

## First, we organized the classes we would need to create

`Elevator.java` is the main file that controls the elevator.
The `Elevator` class imports and uses components from two packages: `elevatorelements` and `datastructures`.

- `Door.java` contains the state of the elevator's doors. (elevatorelements package)
- `Motor.java` contains the state of the elevator's motor and also the fixed speed of the elevator. (elevatorelements package)
- `Cage.java` contains the dimensions of the elevator. (elevatorelements package)

- `Queue.java` 
Also, we created a custom queue that is thread-safe and space-optimized. The standard queue in Java is not thread-safe (even though thread-safe implementations exist in `java.util.concurrent`) and is typically based on a Linked List, which requires the creation and deletion of multiple objects (the nodes of the queue) during push and pop operations. 
On the other hand, we implemented the queue using a **circular array**, which requires zero allocation or deletion of objects at runtime — just the movement of pointers (`head` and `tail`). 
The only limitation of a circular array is that it has a fixed capacity. For instance, if the queue has a maximum capacity of 1,000 slots and we needed 1,001, it wouldn't be able to store it. While a hybrid approach combining a circular array with a Linked List would handle dynamic scaling, in a realistic scenario for a single elevator, having a queue with 1,000 slots is more than enough. (datastructures package)

## Then we built the main structure of each .java file

## Main problems we faced

**How we could have multiple elevators run at the same time but independently**
- We asked AI for the best solution, and it suggested using **threads**. Threads also gave us the option to use `Thread.sleep()`, which we used to simulate the elevator's movement. We basically moved the elevator a certain amount of meters each time and then put the elevator's thread to sleep. We chose to update its position 4 times per second (4 FPS), though we can fine-tune this later. 

**What we learned from AI:**
- Threads are objects that manage the execution of other tasks.
- The object that a thread handles must implement the `Runnable` interface.
- `Runnable` objects have a `run()` method which executes when the thread starts.
- `Thread.start()` is the correct function to launch a thread (instead of calling `run()` directly).
- `Thread.sleep()` throws an `InterruptedException` which must be handled.
- Variables accessed by multiple threads require `volatile` for visibility.
- Critical sections or compound operations accessed by multiple threads require `synchronized` to prevent race conditions.

**How to make the queue handle multiple types of objects**
- We wanted a versatile queue that could be reused for different data types rather than being strictly limited to integers or doubles.
- Therefore, we used **Generics** (`<T>`).
- Since Java does not allow creating a direct generic array (e.g., `new T[]`), we implemented the underlying array using `Object` and cast the elements down to `T` when retrieving them.

**What we learned from AI:**
- We should use @SuppressWarnings("unchecked") when we created the array of objects and casted it down to T objects.
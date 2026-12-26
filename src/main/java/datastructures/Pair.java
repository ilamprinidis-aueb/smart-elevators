package datastructures;

// TODO replace with java pair
public class Pair<A, B> {
  public A first;
  public B second;

  // alternative names
  public A x = first;
  public B y = second;

  public Pair(A first, B second) {
    this.first = first;
    this.second = second;
  }
}

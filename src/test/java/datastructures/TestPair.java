package datastructures;

import org.junit.Assert;
import org.junit.Test;

public class TestPair {

  @Test
  public void constructorSetsFirstAndSecond() {
    Pair<String, Integer> pair = new Pair<>("floor", 3);

    Assert.assertEquals("floor", pair.first);
    Assert.assertEquals(Integer.valueOf(3), pair.second);
  }

  @Test
  public void allowsNullValues() {
    Pair<String, Integer> pair = new Pair<>(null, null);

    Assert.assertNull(pair.first);
    Assert.assertNull(pair.second);
  }

  @Test
  public void fieldsCanBeReassigned() {
    Pair<String, Integer> pair = new Pair<>("a", 1);

    pair.first = "b";
    pair.second = 2;

    Assert.assertEquals("b", pair.first);
    Assert.assertEquals(Integer.valueOf(2), pair.second);
  }
}
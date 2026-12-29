package evaluation.run;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.sun.net.httpserver.HttpServer;
import evaluation.client.ElevatorApi;
import evaluation.client.HttpJson;
import evaluation.fake.FakeElevator;
import evaluation.scenario.Passenger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

/** Τι λέει το TS όταν ένας ανελκυστήρας δεν απαντά στο polling. */
public class ElevatorPollerTest {

  private static final String NOBODY = "http://127.0.0.1:1";

  private final TripTracker tracker = new TripTracker();
  private final List<String> notices = new ArrayList<>();

  private ElevatorPoller poller(Map<String, String> urls) {
    return new ElevatorPoller(
        new ElevatorApi(new HttpJson(), urls), tracker, 20, () -> 0L, notices::add);
  }

  private static void poll(ElevatorPoller poller, int times) {
    for (int i = 0; i < times; i++) {
      poller.pollOnce();
    }
  }

  @Test
  public void reportsASilentElevatorOnceAfterThreeFailuresInARow() throws Exception {
    try (FakeElevator a = new FakeElevator("A")) {
      ElevatorPoller poller = poller(Map.of("A", a.url(), "B", NOBODY));

      poll(poller, 2);
      assertEquals(List.of(), notices); // μπορεί να ήταν τυχαίο

      poll(poller, 5);
      assertEquals(1, notices.size());
      assertTrue(notices.get(0), notices.get(0).contains("ανελκυστήρας B"));
      assertTrue(notices.get(0), notices.get(0).contains("καμία απάντηση"));
      assertEquals(7, poller.failedPolls());
    }
  }

  @Test
  public void anAnswerResetsTheCount() throws Exception {
    AtomicInteger code = new AtomicInteger(500);
    byte[] body = "{\"elevatorId\":\"A\",\"doorState\":\"CLOSE\"}".getBytes(StandardCharsets.UTF_8);
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        ex -> {
          ex.sendResponseHeaders(code.get(), body.length);
          ex.getResponseBody().write(body);
          ex.close();
        });
    server.start();
    try {
      ElevatorPoller poller =
          poller(Map.of("A", "http://127.0.0.1:" + server.getAddress().getPort()));

      poll(poller, 2);
      code.set(200);
      poll(poller, 1);
      code.set(500);
      poll(poller, 2);
      assertEquals(List.of(), notices); // 4 αποτυχίες, αλλά όχι 3 στη σειρά

      poll(poller, 1);
      assertEquals(1, notices.size());
    } finally {
      server.stop(0);
    }
  }

  @Test
  public void saysTheCodeWhenTheElevatorDoesNotKnowTheId() throws Exception {
    try (FakeElevator a = new FakeElevator("A")) {
      poll(poller(Map.of("Z", a.url())), 3);

      assertTrue(notices.get(0), notices.get(0).contains("απάντησε 404"));
    }
  }

  @Test
  public void aWrongAddressDoesNotStopTheOtherElevators() throws Exception {
    Trip trip = new Trip(new Passenger(1, 0, 4, 0), "A", 0, 200, 1);
    tracker.register(trip);
    try (FakeElevator a = new FakeElevator("A")) {
      a.addStop(4);
      Map<String, String> urls = new LinkedHashMap<>(); // ο λάθος πρώτος
      urls.put("B", "localhost:8082");
      urls.put("A", a.url());

      poll(poller(urls), 3);
    }

    assertTrue(trip.boarded());
    assertTrue(notices.get(0), notices.get(0).contains("λάθος διεύθυνση"));
  }
}

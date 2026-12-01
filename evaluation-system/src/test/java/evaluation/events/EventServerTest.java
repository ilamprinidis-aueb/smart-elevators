package evaluation.events;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.Test;

import evaluation.api.ElevatorStatus;
import evaluation.client.HttpJson;

/** Το "κουδούνι" του TS: δέχεται σωστά γεγονότα και απορρίπτει τα λάθος, χωρίς να "σκάει". */
public class EventServerTest {

    private final HttpJson http = new HttpJson();

    @Test
    public void acceptsAStatusLikeTheOneFromGetStatus() throws Exception {
        List<ElevatorStatus> got = new CopyOnWriteArrayList<>();
        try (EventServer server = new EventServer(0, got::add)) {
            String url = "http://127.0.0.1:" + server.port() + EventServer.PATH;
            // Το σώμα είναι ίδιο με την απάντηση του GET /status της ομάδας (5 πεδία, πεζό id).
            int code = http.postRaw(url, "{\"elevatorId\":\"a\",\"operatingState\":\"NORMAL\","
                    + "\"currentFloor\":3,\"direction\":\"UP\",\"doorState\":\"OPEN\"}").httpCode();

            assertEquals(200, code);
            assertEquals(1, server.received());
            assertEquals("a", got.get(0).elevatorId());
            assertEquals(3, got.get(0).currentFloor());
            assertEquals("OPEN", got.get(0).doorState());
        }
    }

    @Test
    public void rejectsMissingFieldsAndBrokenJson() throws Exception {
        List<ElevatorStatus> got = new CopyOnWriteArrayList<>();
        try (EventServer server = new EventServer(0, got::add)) {
            String url = "http://127.0.0.1:" + server.port() + EventServer.PATH;

            assertEquals(400, http.postRaw(url, "{\"elevatorId\":\"a\",\"doorState\":\"OPEN\"}").httpCode()); // χωρίς όροφο
            assertEquals(400, http.postRaw(url, "{\"currentFloor\":2,\"doorState\":\"OPEN\"}").httpCode());   // χωρίς id
            assertEquals(400, http.postRaw(url, "{\"elevatorId\":").httpCode());                             // χαλασμένο
            assertEquals(405, http.get(url, String.class).httpCode());                                       // GET αντί για POST

            assertEquals(0, got.size());
            assertEquals(3, server.rejected());
        }
    }
}

package centralelements;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/*
The elevator Client does the Central Control -> Elevator Control communication.
It's just a simple command of telling an elevator to go to a target floor.
*/

public class UiClient {

  // Outgoing JSON request
  public record UiRequest(String message) {}

  private final ObjectMapper mapper = new ObjectMapper();

  // elevator a is listening on port 8081, b on 8082 etc...
  // XXX
  public void sendRequest(String message, int floor)
      throws InterruptedException {
    HttpClient client = HttpClient.newHttpClient();

    try {
      UiRequest payload = new UiRequest(message);
      String json = mapper.writeValueAsString(payload);
      System.out.println(json);

      int port = 9000 + floor; 
      String uiUri = "http://localhost:" + port;

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(uiUri + "/api/v1/ui/" + floor + "/message"))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(json))
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      System.out.println(response.statusCode() + " " + response.body());

    } catch (IOException e) {
      System.out.println(e.getMessage());
    }
  }
}

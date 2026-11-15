package centralelements;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;


/* 
The elevator Client does the Central Control -> Elevator Control communication.
It's just a simple command of telling an elevator to go to a target floor.
*/
public class ElevatorClient {

    public static void sendRequest(int targetFloor) throws Exception{
        HttpClient client = HttpClient.newHttpClient();

        String json = "{  \"targetFloor\":" + "\""+ targetFloor + "\"  }" ;
        System.out.println(json);
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("/api/v1/elevators/a/stops"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println(response.statusCode() + " " + response.body());
    }
}

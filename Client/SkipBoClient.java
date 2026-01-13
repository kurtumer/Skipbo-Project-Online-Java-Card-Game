package Client;

import Client.Model.ClientConnection;
import Client.Model.Protocol;

import java.io.IOException;
import java.util.List;

public class SkipBoClient {
    public static void main(String[] args) {
        String host = (args.length >= 1) ? args[0] : "localhost";
        int port = (args.length >= 2) ? Integer.parseInt(args[1]) : 7777;
        String name = (args.length >= 3) ? args[2] : "Player1";

        try (ClientConnection conn = new ClientConnection(host, port)) {

            conn.startReading(
                    line -> System.out.println("<< " + line),
                    err -> System.out.println("!! " + err.getMessage())
            );

            conn.sendLine(Protocol.hello(name, List.of()));
            System.out.println(">> sent HELLO as " + name);

            Thread.sleep(Long.MAX_VALUE);

        } catch (IOException e) {
            System.out.println("Could not connect: " + e.getMessage());
        } catch (InterruptedException ignored) {
        }
    }
}

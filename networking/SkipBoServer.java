package networking;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * TCP server entrypoint for network play.
 */
public class SkipBoServer {
    public static void main(String[] args) {
        if (args.length < 1) {
            System.out.println("Usage: java networking.SkipBoServer <port> [players] [bots]");
            return;
        }

        int port;
        Integer players = null;
        int bots = 0;
        try {
            port = Integer.parseInt(args[0]);
            if (args.length > 1) {
                players = Integer.parseInt(args[1]);
                if (players < 2 || players > 6) {
                    System.out.println("Players must be between 2 and 6.");
                    return;
                }
                if (args.length > 2) {
                    bots = Integer.parseInt(args[2]);
                    if (bots < 0 || bots > players) {
                        System.out.println("Bots must be between 0 and players.");
                        return;
                    }
                }
            } else if (args.length > 2) {
                System.out.println("Players must be provided when using bots.");
                return;
            }
        } catch (NumberFormatException e) {
            System.out.println("Port, players, and bots must be numbers.");
            return;
        }

        ServerState state = new ServerState(players, bots);// tipo game
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Skip-Bo server listening on port " + port + ".");
            while (true) {
                Socket socket = serverSocket.accept();
                socket.setTcpNoDelay(true);// kak-to razobrat'sa mb i ne nado
                ClientHandler handler = new ClientHandler(socket, state); // pass new socket + game state with list of
                // players and bots
                new Thread(handler, "client-" + socket.getPort()).start();// creation of new thread for the client
            }
        } catch (IOException e) {
            System.out.println("Server error: " + e.getMessage());
        }
    }
}

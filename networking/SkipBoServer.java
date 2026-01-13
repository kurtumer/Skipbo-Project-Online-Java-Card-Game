package networking;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class SkipBoServer {
    public static void main(String[] args) {
        if (args.length < 1) {
            System.out.println("Usage: java networking.SkipBoServer <port> [players]");
            return;
        }

        int port;
        Integer players = null;
        try {
            port = Integer.parseInt(args[0]);
            if (args.length > 1) {
                players = Integer.parseInt(args[1]);
                if (players < 2 || players > 6) {
                    System.out.println("Players must be between 2 and 6.");
                    return;
                }
            }
        } catch (NumberFormatException e) {
            System.out.println("Port (and players) must be numbers.");
            return;
        }

        ServerState state = new ServerState(players);
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Skip-Bo server listening on port " + port + ".");
            while (true) {
                Socket socket = serverSocket.accept();
                socket.setTcpNoDelay(true);
                ClientHandler handler = new ClientHandler(socket, state);
                new Thread(handler, "client-" + socket.getPort()).start();
            }
        } catch (IOException e) {
            System.out.println("Server error: " + e.getMessage());
        }
    }
}

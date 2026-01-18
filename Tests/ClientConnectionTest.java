package Tests;

import networking.ClientConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class ClientConnectionTest {

    private ExecutorService executor;

    @AfterEach
    void tearDown() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    @Test
    void sendAndReadLine_happyFlow() throws Exception {
        executor = Executors.newSingleThreadExecutor();

        try (ServerSocket serverSocket = new ServerSocket(0)) {
            int port = serverSocket.getLocalPort();

            Future<String> serverRead = executor.submit(() -> {
                try (Socket s = serverSocket.accept();
                     BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
                     PrintWriter out = new PrintWriter(new BufferedWriter(new OutputStreamWriter(s.getOutputStream())), true)) {

                    String lineFromClient = in.readLine();
                    out.println("ACK");
                    out.flush();
                    return lineFromClient;
                }
            });

            try (ClientConnection client = new ClientConnection("127.0.0.1", port)) {
                client.send("HELLO");
                assertEquals("ACK", client.readLine(), "Client should read server response");
            }

            assertEquals("HELLO", serverRead.get(2, TimeUnit.SECONDS), "Server should receive client's message");
        }
    }

    @Test
    void send_nullMessage_isIgnoredAndDoesNotSendAnything() throws Exception {
        executor = Executors.newSingleThreadExecutor();

        try (ServerSocket serverSocket = new ServerSocket(0)) {
            int port = serverSocket.getLocalPort();

            Future<String> serverRead = executor.submit(() -> {
                try (Socket s = serverSocket.accept();
                     BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()))) {
                    return in.readLine();
                }
            });

            try (ClientConnection client = new ClientConnection("127.0.0.1", port)) {
                client.send(null);
                client.send("PING");
            }

            assertEquals("PING", serverRead.get(2, TimeUnit.SECONDS), "Null send must not produce a line");
        }
    }

    @Test
    void close_closesUnderlyingSocket_serverSeesEof() throws Exception {
        executor = Executors.newSingleThreadExecutor();

        try (ServerSocket serverSocket = new ServerSocket(0)) {
            int port = serverSocket.getLocalPort();

            Future<String[]> serverReads = executor.submit(() -> {
                try (Socket s = serverSocket.accept();
                     BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()))) {

                    String first = in.readLine();
                    String second = in.readLine();
                    return new String[]{first, second};
                }
            });

            ClientConnection client = new ClientConnection("127.0.0.1", port);
            client.send("ONE");
            client.close();

            String[] lines = serverReads.get(2, TimeUnit.SECONDS);
            assertEquals("ONE", lines[0], "Server should receive the first line before close");
            assertNull(lines[1], "After client closes, server should see EOF (null from readLine)");
        }
    }
}


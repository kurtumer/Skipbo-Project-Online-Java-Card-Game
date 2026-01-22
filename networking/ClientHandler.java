package networking;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;

import protocol.common.ErrorCode;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private final ServerState state;
    private final BufferedReader reader;
    private final PrintWriter writer;
    private volatile boolean running = true;
    private String playerName;
    private String features;
    private volatile boolean endedByDisconnect;

    public ClientHandler(Socket socket, ServerState state) throws IOException {
        this.socket = socket;
        this.state = state;
        this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.writer = new PrintWriter(new BufferedWriter(new OutputStreamWriter(socket.getOutputStream())), true);
    }

    public String getPlayerName() {
        return playerName;
    }

    void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public String getFeatures() {
        return features;
    }

    void setFeatures(String features) {
        this.features = features;
    }

    void markGameEndedByDisconnect() {
        this.endedByDisconnect = true;
    }

    void clearGameEndedByDisconnect() {
        this.endedByDisconnect = false;
    }

    boolean isGameEndedByDisconnect() {
        return endedByDisconnect;
    }

    public void send(String message) {
        if (message == null) {
            return;
        }
        logLine("OUT", message);
        synchronized (writer) {
            writer.println(message);
            writer.flush();
        }
    }

    public void sendError(ErrorCode code) {
        send(new protocol.server.Error(code).transformToProtocolString());
    }

    @Override
    public void run() {
        try {
            String line;
            while (running && (line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                logLine("IN", line);
                handleLine(line);
            }
        } catch (IOException ignored) {
            // Treat as disconnect.
        } finally {
            running = false;
            state.handleDisconnect(this);
            close();
        }
    }

    private void handleLine(String line) {
        state.routeLine(this, line);
    }

    private void logLine(String direction, String line) {
        if (!Boolean.getBoolean("skipbo.server.log")) {
            return;
        }
        String who = playerName != null ? playerName : String.valueOf(socket.getRemoteSocketAddress());
        System.out.println(direction + " " + who + ": " + line);
    }

    public void close() {
        running = false;
        try {
            socket.close();
        } catch (IOException ignored) {
            // Ignore close errors.
        }
    }
}

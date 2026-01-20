package networking;

import protocol.Command;
import protocol.client.Game;
import protocol.client.Hello;
import protocol.common.ErrorCode;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Locale;
import java.util.regex.Pattern;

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

    public void send(String message) {
        if (message == null) {
            return;
        }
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
        String[] parts = line.split(Pattern.quote(Command.SEPERATOR), -1);
        if (parts.length == 0) {
            sendError(ErrorCode.INVALID_COMMAND);
            return;
        }

        String command = parts[0].trim().toUpperCase(Locale.ROOT);

        if (playerName == null) {
            if (!Hello.COMMAND.equals(command)) {
                sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                close();
                return;
            }
            if (parts.length != 3) {
                sendError(ErrorCode.INVALID_COMMAND);
                close();
                return;
            }
            boolean accepted = state.handleHello(this, parts);
            if (!accepted) {
                close();
            }
            return;
        }

        if (Game.COMMAND.equals(command)) {
            if (parts.length != 2) {
                sendError(ErrorCode.INVALID_COMMAND);
                return;
            }
            state.handleGameRequest(this, parts);
            return;
        }

        GameRoom room = state.getGameRoom();
        if (room == null) {
            if (endedByDisconnect) {
                sendError(ErrorCode.PLAYER_DISCONNECTED);
                return;
            }
            sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        room.handleCommand(this, command, parts);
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

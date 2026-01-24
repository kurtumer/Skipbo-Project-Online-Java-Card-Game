package networking;

import protocol.Command;
import protocol.ProtocolCodec;
import protocol.client.Chat;
import protocol.client.Game;
import protocol.client.Hello;
import protocol.common.ErrorCode;
import protocol.common.Feature;
import protocol.server.Queue;
import protocol.server.Welcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class ServerState {
    private final Map<String, ClientHandler> clientsByName = new HashMap<>();
    private final Map<ClientHandler, String> namesByHandler = new HashMap<>();
    private final List<ClientHandler> joinOrder = new ArrayList<>();
    private Integer expectedPlayers;
    private final int botCount;
    private GameRoom gameRoom;

    /**
     * Constructor for the ServerState class.
     * Initializes the server state with a specified number of expected players and bot count.
     * Also checks if the game can be started immediately based on the provided player and bot details.
     *
     * @param expectedPlayers the number of players expected to join the game; can be null if unspecified
     * @param botCount the number of bot players to be used in the game; must be 0 or greater
     */
    public ServerState(Integer expectedPlayers, int botCount) {
        this.expectedPlayers = expectedPlayers;
        this.botCount = Math.max(0, botCount);
        if (expectedPlayers != null && expectedPlayers == this.botCount) {
            maybeStartGame();
        }
    }

    /**
     * Routes a command line received from a client to the appropriate handling logic,
     * based on the command contained in the line. The method processes the command,
     * validates it, and executes the corresponding actions or sends appropriate error
     * responses if the command is invalid or not allowed in the current state.
     *
     * @param handler The {@code ClientHandler} instance representing the client sending the command.
     *                This object provides information about the client and methods to send responses
     *                back to it.
     * @param line The command line sent by the client, which is expected to follow a predefined
     *             protocol format. The line is parsed to determine the command and its parameters.
     */
    public void routeLine(ClientHandler handler, String line) {
        String[] parts = line.split(Pattern.quote(Command.SEPERATOR), -1);
        if (parts.length == 0) {
            handler.sendError(ErrorCode.INVALID_COMMAND);
            return;
        }
        String command = parts[0].trim().toUpperCase(Locale.ROOT);

        if (handler.getPlayerName() == null) {
            if (!Hello.COMMAND.equals(command)) {
                handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                handler.close();
                return;
            }
            if (parts.length < 2 || parts.length > 3) {
                handler.sendError(ErrorCode.INVALID_COMMAND);
                handler.close();
                return;
            }
            boolean accepted = handleHello(handler, parts);
            if (!accepted) {
                handler.close();
            }
            return;
        }

        if (Game.COMMAND.equals(command)) {
            if (parts.length != 2) {
                handler.sendError(ErrorCode.INVALID_COMMAND);
                return;
            }
            handleGameRequest(handler, parts);
            return;
        }

        if (Chat.COMMAND.equals(command)) {
            if (parts.length < 2) {
                handler.sendError(ErrorCode.INVALID_COMMAND);
                return;
            }
            String message = String.join(Command.SEPERATOR, Arrays.copyOfRange(parts, 1, parts.length));
            if (message.isBlank()) {
                handler.sendError(ErrorCode.INVALID_COMMAND);
                return;
            }
            String payload = new protocol.server.Chat(handler.getPlayerName(), message).transformToProtocolString();
            broadcast(payload);
            return;
        }

        GameRoom room = getGameRoom();
        if (room == null) {
            if (handler.isGameEndedByDisconnect()) {
                handler.sendError(ErrorCode.PLAYER_DISCONNECTED);
                return;
            }
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        room.handleCommand(handler, command, parts);
    }

    public boolean handleHello(ClientHandler handler, String[] parts) {
        String name = parts.length > 1 ? parts[1].trim() : "";
        String featureRaw = parts.length > 2 ? parts[2].trim() : "";

        if (!ProtocolCodec.isValidPlayerName(name)) {
            handler.sendError(ErrorCode.INVALID_PLAYER_NAME);
            return false;
        }

        Feature[] features = ProtocolCodec.parseFeaturesStrict(featureRaw);
        if (features == null) {
            handler.sendError(ErrorCode.INVALID_COMMAND);
            return false;
        }

        synchronized (this) {
            if (gameRoom != null) {
                handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                return false;
            }
            int maxHumans = expectedPlayers == null ? Integer.MAX_VALUE : Math.max(0, expectedPlayers - botCount);
            if (clientsByName.size() >= maxHumans) {
                handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                return false;
            }
            if (clientsByName.containsKey(name)) {
                handler.sendError(ErrorCode.NAME_IN_USE);
                return false;
            }

            clientsByName.put(name, handler);
            namesByHandler.put(handler, name);
            joinOrder.add(handler);
            handler.setPlayerName(name);
            handler.setFeatures(featureRaw);
        }

        String welcome = new Welcome(name, features).transformToProtocolString();
        handler.send(welcome);
        broadcastToOthers(handler, welcome);
        maybeStartGame();
        return true;
    }

    public void handleGameRequest(ClientHandler handler, String[] parts) {
        int requested;
        try {
            requested = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : -1;
        } catch (NumberFormatException e) {
            handler.sendError(ErrorCode.INVALID_COMMAND);
            return;
        }

        if (requested < 2 || requested > 6 || requested < botCount) {
            handler.sendError(ErrorCode.INVALID_COMMAND);
            return;
        }

        boolean accepted = false;
        boolean alreadyStarting = false;
        synchronized (this) {
            if (gameRoom != null) {
                if (expectedPlayers != null && expectedPlayers == requested) {
                    alreadyStarting = true;
                } else {
                    handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                    return;
                }
            } else {
                if (expectedPlayers == null) {
                    int requiredHumans = Math.max(0, requested - botCount);
                    if (clientsByName.size() > requiredHumans) {
                        handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                        return;
                    }
                    expectedPlayers = requested;
                    accepted = true;
                } else if (expectedPlayers == requested) {
                    accepted = true;
                } else {
                    handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                    return;
                }
            }
        }

        if (accepted) {
            handler.send(new Queue().transformToProtocolString());
            maybeStartGame();
        } else if (alreadyStarting) {

        }
    }

    private void broadcastToOthers(ClientHandler sender, String message) {
        List<ClientHandler> snapshot;
        synchronized (this) {
            snapshot = new ArrayList<>(joinOrder);
        }
        for (ClientHandler handler : snapshot) {
            if (handler == sender) {
                continue;
            }
            handler.send(message);
        }
    }

    public synchronized GameRoom getGameRoom() {
        return gameRoom;
    }

    public void handleDisconnect(ClientHandler handler) {
        String name;
        synchronized (this) {
            name = namesByHandler.remove(handler);
            if (name == null) {
                return;
            }
            clientsByName.remove(name);
            joinOrder.remove(handler);
        }

        GameRoom room = getGameRoom();
        if (room != null) {
            room.playerDisconnected(name);
        }
    }

    public void endRoom() {
        synchronized (this) {
            gameRoom = null;
            expectedPlayers = null;
        }
    }

    public void broadcast(String message) {
        List<ClientHandler> snapshot;
        synchronized (this) {
            snapshot = new ArrayList<>(joinOrder);
        }
        for (ClientHandler handler : snapshot) {
            handler.send(message);
        }
    }

    private void maybeStartGame() {
        GameRoom roomToStart = null;
        List<ClientHandler> handlersSnapshot = null;
        synchronized (this) {
            if (gameRoom == null && expectedPlayers != null) {
                int requiredHumans = Math.max(0, expectedPlayers - botCount);
                if (clientsByName.size() >= requiredHumans) {
                    List<ClientHandler> handlers = new ArrayList<>(joinOrder.subList(0, requiredHumans));
                    roomToStart = new GameRoom(this, handlers, botCount);
                }
            }
            if (roomToStart != null) {
                gameRoom = roomToStart;
                handlersSnapshot = new ArrayList<>(joinOrder);
            }
        }
        if (roomToStart != null) {
            for (ClientHandler handler : handlersSnapshot) {
                handler.clearGameEndedByDisconnect();
            }
            Thread runner = new Thread(roomToStart::start, "game-room");
            runner.setDaemon(true);
            runner.start();
        }
    }

}

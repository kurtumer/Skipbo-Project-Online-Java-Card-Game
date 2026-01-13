package networking;

import protocol.common.ErrorCode;
import protocol.common.Feature;
import protocol.server.Queue;
import protocol.server.Welcome;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class ServerState {
    private static final Pattern NAME_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{1,30}$");

    private final Map<String, ClientHandler> clientsByName = new HashMap<>();
    private final Map<ClientHandler, String> namesByHandler = new HashMap<>();
    private final List<ClientHandler> joinOrder = new ArrayList<>();
    private Integer expectedPlayers;
    private GameRoom gameRoom;

    public ServerState(Integer expectedPlayers) {
        this.expectedPlayers = expectedPlayers;
    }

    public boolean handleHello(ClientHandler handler, String[] parts) {
        String name = parts.length > 1 ? parts[1].trim() : "";
        String featureRaw = parts.length > 2 ? parts[2].trim() : "";

        if (!NAME_PATTERN.matcher(name).matches()) {
            handler.sendError(ErrorCode.INVALID_PLAYER_NAME);
            return false;
        }

        Feature[] features = parseFeatures(featureRaw);

        synchronized (this) {
            if (gameRoom != null) {
                handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                return false;
            }
            if (expectedPlayers != null && clientsByName.size() >= expectedPlayers) {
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

        broadcast(new Welcome(name, features).transformToProtocolString());
        maybeStartGame();
        return true;
    }

    public void handleGameRequest(ClientHandler handler, String[] parts) {
        int requested;
        try {
            requested = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : -1;
        } catch (NumberFormatException e) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        if (requested < 2 || requested > 6) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        boolean accepted = false;
        synchronized (this) {
            if (gameRoom != null) {
                handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                return;
            }
            if (expectedPlayers == null) {
                expectedPlayers = requested;
                accepted = true;
            } else if (expectedPlayers == requested) {
                accepted = true;
            } else {
                handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
                return;
            }
        }

        if (accepted) {
            handler.send(new Queue().transformToProtocolString());
            maybeStartGame();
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
        synchronized (this) {
            if (gameRoom == null && expectedPlayers != null && clientsByName.size() >= expectedPlayers) {
                List<ClientHandler> handlers = new ArrayList<>(joinOrder.subList(0, expectedPlayers));
                roomToStart = new GameRoom(this, handlers);
                gameRoom = roomToStart;
            }
        }
        if (roomToStart != null) {
            roomToStart.start();
        }
    }

    private Feature[] parseFeatures(String raw) {
        if (raw == null || raw.isBlank()) {
            return new Feature[0];
        }
        Set<Feature> features = new HashSet<>();
        for (char c : raw.toUpperCase().toCharArray()) {
            if (c == Feature.CHAT.getLetter()) {
                features.add(Feature.CHAT);
            } else if (c == Feature.LOBBY.getLetter()) {
                features.add(Feature.LOBBY);
            } else if (c == Feature.MASTER.getLetter()) {
                features.add(Feature.MASTER);
            }
        }
        return features.toArray(new Feature[0]);
    }
}

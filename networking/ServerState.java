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
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public class ServerState {
    private static final Pattern NAME_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{1,30}$");

    private final Map<String, ClientHandler> clientsByName = new HashMap<>();
    private final Map<ClientHandler, String> namesByHandler = new HashMap<>();
    private final List<ClientHandler> joinOrder = new ArrayList<>();
    private Integer expectedPlayers;
    private final int botCount;
    private GameRoom gameRoom;

    public ServerState(Integer expectedPlayers, int botCount) {
        this.expectedPlayers = expectedPlayers;
        this.botCount = Math.max(0, botCount);
        if (expectedPlayers != null && expectedPlayers == this.botCount) {
            maybeStartGame();
        }
    }

    public boolean handleHello(ClientHandler handler, String[] parts) {
        String name = parts.length > 1 ? parts[1].trim() : "";
        String featureRaw = parts.length > 2 ? parts[2].trim() : "";

        if (!NAME_PATTERN.matcher(name).matches()) {
            handler.sendError(ErrorCode.INVALID_PLAYER_NAME);
            return false;
        }

        Feature[] features = parseFeatures(featureRaw);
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

        handler.send(new Welcome(name, features).transformToProtocolString());
        maybeStartGame();
        return true;
    }

    public void handleGameRequest(ClientHandler handler, String[] parts) {
        if (getGameRoom() != null) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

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
        synchronized (this) {
            if (gameRoom != null) {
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
            if (gameRoom == null && expectedPlayers != null) {
                int requiredHumans = Math.max(0, expectedPlayers - botCount);
                if (clientsByName.size() >= requiredHumans) {
                    List<ClientHandler> handlers = new ArrayList<>(joinOrder.subList(0, requiredHumans));
                    roomToStart = new GameRoom(this, handlers, botCount);
                }
            }
            if (roomToStart != null) {
                gameRoom = roomToStart;
            }
        }
        if (roomToStart != null) {
            Thread runner = new Thread(roomToStart::start, "game-room");
            runner.setDaemon(true);
            runner.start();
        }
    }

    private Feature[] parseFeatures(String raw) {
        if (raw == null || raw.isBlank()) {
            return new Feature[0];
        }
        String value = raw.toUpperCase(Locale.ROOT);
        Set<Feature> features = new HashSet<>();
        char prev = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            Feature feature = switch (c) {
                case 'C' -> Feature.CHAT;
                case 'L' -> Feature.LOBBY;
                case 'M' -> Feature.MASTER;
                default -> null;
            };
            if (feature == null || c < prev || !features.add(feature)) {
                return null;
            }
            prev = c;
        }
        return features.toArray(new Feature[0]);
    }
}

package networking;

import Local.Model.Moves.CardMoves;
import Local.Model.Moves.Moves;
import Local.Model.Moves.StockMoves;
import Local.Model.Players.NaiveStrategy;
import Local.Model.Players.SmartStrategy;

import protocol.ProtocolCodec;
import protocol.ProtocolException;
import protocol.client.End;
import protocol.client.Game;
import protocol.client.Hand;
import protocol.client.Hello;
import protocol.client.Play;
import protocol.client.Table;
import protocol.common.Card;
import protocol.common.Feature;
import protocol.common.position.HandPosition;
import protocol.common.position.NumberedPilePosition;
import protocol.common.position.StockPilePosition;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Protocol-compliant bot client that plays using SmartStrategy via RemoteGameState.
 */
public class SkipBoBotClient {
    private static final long TURN_POLL_MS = 40L;
    private static final long UPDATE_WAIT_MS = 1500L;
    private static final long TURN_BUDGET_MS = 30000L;
    private static final long TURN_SAFETY_MS = 1500L;
    private static final long MOVE_BUDGET_MS = 25000L;
    private static final long SMART_REQUIRED_MS = MOVE_BUDGET_MS + TURN_SAFETY_MS;
    private static final int MAX_TURN_ERRORS = 2;

    public static void main(String[] args) {
        if (args.length < 3) {
            System.out.println("Usage: java networking.SkipBoBotClient <host> <port> <name> [players]");
            return;
        }

        String host = args[0];
        int port;
        String name = args[2];
        Integer players = null;
        boolean assumeStockCounts = isLocalHost(host);

        try {
            port = Integer.parseInt(args[1]);
            if (args.length > 3) {
                players = Integer.parseInt(args[3]);
            }
        } catch (NumberFormatException e) {
            System.out.println("Port (and players) must be numbers.");
            return;
        }

        configureBotBudgets();
        try (ClientConnection connection = new ClientConnection(host, port)) {
            RemoteGameState state = new RemoteGameState(name, assumeStockCounts);
            ProtocolGameViewBuilder builder = new ProtocolGameViewBuilder(name);
            SmartStrategy strategy = new SmartStrategy();
            NaiveStrategy quickStrategy = new NaiveStrategy();
            AtomicBoolean running = new AtomicBoolean(true);

            connection.send(hello(name, new Feature[0]));

            Thread reader = new Thread(() -> {
                try {
                    String line;
            while ((line = connection.readLine()) != null) {
                RemoteGameState.Update update = state.applyMessage(line);
                if (update.notice != null) {
                    System.out.println(update.notice);
                }
            }
                } catch (IOException ignored) {
                    // Connection closed.
                } finally {
                    running.set(false);
                }
            }, "bot-server-reader");
            reader.setDaemon(true);
            reader.start();

            if (players != null) {
                maybeRequestGame(connection, state, players);
            }

            while (running.get()) {
                if (state.isFinished()) {
                    break;
                }
                if (state.isStarted() && state.isYourTurn()) {
                    playTurn(connection, state, builder, strategy, quickStrategy);
                }
                try {
                    Thread.sleep(TURN_POLL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        } catch (IOException e) {
            System.out.println("Connection error: " + e.getMessage());
        }
    }

    private static void playTurn(ClientConnection connection, RemoteGameState state,
                                 ProtocolGameViewBuilder builder, SmartStrategy strategy,
                                 NaiveStrategy quickStrategy) {
        if (state.isFinished()) {
            return;
        }
        long turnStart = System.currentTimeMillis();
        syncState(connection, state);
        int errorCount = 0;
        while (state.isYourTurn()) {
            long remaining = remainingTurnMs(turnStart);
            if (remaining <= TURN_SAFETY_MS) {
                long version = state.getVersion();
                String lastEvent = state.getLastEvent();
                if (sendRandomDiscard(connection, state)) {
                    connection.send(end());
                    waitForUpdate(state, version, lastEvent);
                } else {
                    syncState(connection, state);
                }
                return;
            }
            long version = state.getVersion();
            String lastEvent = state.getLastEvent();
            ProtocolGameViewBuilder.EnhancedFairView view = builder.build(state);
            if (view.self == null) {
                return;
            }
            Moves move = remaining >= SMART_REQUIRED_MS
                    ? strategy.determineMoveWithSeen(view.game, view.self, view.seenNumbers, view.seenWild, view.seenTotal)
                    : quickStrategy.determineMove(view.game, view.self);
            if (move == null) {
                if (sendRandomDiscard(connection, state)) {
                    connection.send(end());
                    waitForUpdate(state, version, lastEvent);
                } else {
                    syncState(connection, state);
                }
                return;
            }
            boolean sent = sendMove(connection, state, move);
            if (!sent) {
                if (sendRandomDiscard(connection, state)) {
                    connection.send(end());
                    waitForUpdate(state, version, lastEvent);
                } else {
                    syncState(connection, state);
                }
                return;
            }
            if (move.endTurn()) {
                UpdateStatus playStatus = waitForUpdate(state, version, lastEvent);
                if (playStatus == UpdateStatus.ERROR) {
                    errorCount++;
                    if (errorCount >= MAX_TURN_ERRORS) {
                        if (sendRandomDiscard(connection, state)) {
                            connection.send(end());
                            waitForUpdate(state, version, lastEvent);
                        } else {
                            syncState(connection, state);
                        }
                        return;
                    }
                    syncState(connection, state);
                    continue;
                }
                long endVersion = state.getVersion();
                String endEvent = state.getLastEvent();
                connection.send(end());
                waitForUpdate(state, endVersion, endEvent);
                return;
            }
            UpdateStatus status = waitForUpdate(state, version, lastEvent);
            if (status == UpdateStatus.ERROR) {
                errorCount++;
                if (errorCount >= MAX_TURN_ERRORS) {
                    if (sendRandomDiscard(connection, state)) {
                        connection.send(end());
                        waitForUpdate(state, version, lastEvent);
                    } else {
                        syncState(connection, state);
                    }
                    return;
                }
                syncState(connection, state);
            } else if (status == UpdateStatus.TIMEOUT) {
                syncState(connection, state);
            }
        }
    }

    private static boolean sendMove(ClientConnection connection, RemoteGameState state, Moves move) {
        if (move instanceof StockMoves sm) {
            StockPilePosition from = new StockPilePosition();
            NumberedPilePosition to = new NumberedPilePosition(
                    NumberedPilePosition.Pile.BUILDING_PILE,
                    sm.getBuildIndex()
            );
            connection.send(play(from, to));
            return true;
        }
        if (move instanceof CardMoves cm) {
            if (cm.getFromPile() == 'h') {
                List<String> hand = state.getHand();
                int idx = cm.getFromIndex();
                if (idx < 1 || idx > hand.size()) {
                    return false;
                }
                Card card = parseCardToken(hand.get(idx - 1));
                if (card == null) {
                    return false;
                }
                HandPosition from = new HandPosition(card);
                if (cm.getToPile() == 'b') {
                    NumberedPilePosition to = new NumberedPilePosition(
                            NumberedPilePosition.Pile.BUILDING_PILE,
                            cm.getToIndex()
                    );
                    connection.send(play(from, to));
                    return true;
                }
                if (cm.getToPile() == 'd') {
                    NumberedPilePosition to = new NumberedPilePosition(
                            NumberedPilePosition.Pile.DISCARD_PILE,
                            cm.getToIndex() - 1
                    );
                    connection.send(play(from, to));
                    return true;
                }
            }
            if (cm.getFromPile() == 'd' && cm.getToPile() == 'b') {
                NumberedPilePosition from = new NumberedPilePosition(
                        NumberedPilePosition.Pile.DISCARD_PILE,
                        cm.getFromIndex() - 1
                );
                NumberedPilePosition to = new NumberedPilePosition(
                        NumberedPilePosition.Pile.BUILDING_PILE,
                        cm.getToIndex()
                );
                connection.send(play(from, to));
                return true;
            }
        }
        return false;
    }

    private static UpdateStatus waitForUpdate(RemoteGameState state, long version, String lastEvent) {
        long deadline = System.currentTimeMillis() + UPDATE_WAIT_MS;
        while (state.getVersion() == version && state.isYourTurn()) {
            String event = state.getLastEvent();
            if (event != null && !event.equals(lastEvent) && isErrorEvent(event)) {
                return UpdateStatus.ERROR;
            }
            if (System.currentTimeMillis() >= deadline) {
                break;
            }
            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return UpdateStatus.TIMEOUT;
            }
        }
        return state.getVersion() == version ? UpdateStatus.TIMEOUT : UpdateStatus.UPDATED;
    }

    private static boolean isErrorEvent(String event) {
        String value = event == null ? "" : event.trim();
        return value.startsWith("Error ") || value.startsWith("Server error");
    }

    private static boolean sendRandomDiscard(ClientConnection connection, RemoteGameState state) {
        List<String> hand = state.getHand();
        if (hand.isEmpty()) {
            return false;
        }
        int cardIndex = ThreadLocalRandom.current().nextInt(hand.size());
        Card card = parseCardToken(hand.get(cardIndex));
        if (card == null) {
            return false;
        }
        int discardIndex = ThreadLocalRandom.current().nextInt(RemoteGameState.DISCARD_PILES);
        HandPosition from = new HandPosition(card);
        NumberedPilePosition to = new NumberedPilePosition(
                NumberedPilePosition.Pile.DISCARD_PILE,
                discardIndex
        );
        connection.send(play(from, to));
        return true;
    }

    private static long remainingTurnMs(long turnStart) {
        long elapsed = System.currentTimeMillis() - turnStart;
        return TURN_BUDGET_MS - elapsed;
    }

    private static void configureBotBudgets() {
        setPropertyIfUnset("skipbo.rollout.ms", Long.toString(MOVE_BUDGET_MS));
        setPropertyIfUnset("skipbo.rollout.max", "160000");
        setPropertyIfUnset("skipbo.rollout.plies", "160");
    }

    private static void maybeRequestGame(ClientConnection connection, RemoteGameState state, int players) {
        long deadline = System.currentTimeMillis() + 800L;
        while (System.currentTimeMillis() < deadline) {
            if (state.isStarted() || state.isQueued()) {
                return;
            }
            try {
                Thread.sleep(50L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        if (!state.isStarted() && !state.isQueued()) {
            connection.send(game(players));
        }
    }

    private static void setPropertyIfUnset(String key, String value) {
        String current = System.getProperty(key);
        if (current == null || current.isBlank()) {
            System.setProperty(key, value);
        }
    }

    private static String hello(String name, Feature[] features) {
        return new Hello(name, features).transformToProtocolString();
    }

    private static String game(int players) {
        return new Game(players).transformToProtocolString();
    }

    private static String play(protocol.common.position.Position from, protocol.common.position.Position to) {
        return new Play(from, to).transformToProtocolString();
    }

    private static String end() {
        return new End().transformToProtocolString();
    }

    private static String table() {
        return new Table().transformToProtocolString();
    }

    private static String hand() {
        return new Hand().transformToProtocolString();
    }

    private static Card parseCardToken(String token) {
        ProtocolCodec.CardToken parsed = ProtocolCodec.parseCardToken(token, false);
        if (parsed == null) {
            return null;
        }
        if (parsed.skipBo) {
            return new Card((Integer) null);
        }
        try {
            return new Card(parsed.number.intValue());
        } catch (ProtocolException e) {
            return null;
        }
    }

    private static boolean isLocalHost(String host) {
        if (host == null) {
            return false;
        }
        String value = host.trim().toLowerCase();
        return value.equals("localhost") || value.equals("127.0.0.1") || value.equals("::1");
    }

    private static void syncState(ClientConnection connection, RemoteGameState state) {
        long version = state.getVersion();
        String lastEvent = state.getLastEvent();
        connection.send(table());
        connection.send(hand());
        UpdateStatus status = waitForUpdate(state, version, lastEvent);
        if (status == UpdateStatus.TIMEOUT && state.getHand().isEmpty()) {
            version = state.getVersion();
            lastEvent = state.getLastEvent();
            connection.send(table());
            connection.send(hand());
            waitForUpdate(state, version, lastEvent);
        }
    }

    private enum UpdateStatus {
        UPDATED,
        ERROR,
        TIMEOUT
    }
}

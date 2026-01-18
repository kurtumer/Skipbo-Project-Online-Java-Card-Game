package networking;

import Local.Model.Moves.CardMoves;
import Local.Model.Moves.Moves;
import Local.Model.Moves.StockMoves;
import Local.Model.Players.NaiveStrategy;
import Local.Model.Players.SmartStrategy;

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
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Protocol-compliant bot client that plays using SmartStrategy via RemoteGameState.
 */
public class SkipBoBotClient {
    private static final long TURN_POLL_MS = 40L;
    private static final long UPDATE_WAIT_MS = 1500L;
    private static final long TURN_BUDGET_MS = 25000L;
    private static final long TURN_SAFETY_MS = 1500L;
    private static final long MOVE_BUDGET_MS = 10000L;
    private static final long SMART_REQUIRED_MS = (MOVE_BUDGET_MS * 2) + TURN_SAFETY_MS;

    public static void main(String[] args) {
        if (args.length < 3) {
            System.out.println("Usage: java networking.SkipBoBotClient <host> <port> <name> [players]");
            return;
        }

        String host = args[0];
        int port;
        String name = args[2];
        Integer players = null;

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
            RemoteGameState state = new RemoteGameState(name);
            ProtocolGameViewBuilder builder = new ProtocolGameViewBuilder(name);
            SmartStrategy strategy = new SmartStrategy();
            NaiveStrategy quickStrategy = new NaiveStrategy();
            AtomicBoolean running = new AtomicBoolean(true);

            connection.send(hello(name, new Feature[0]));
            if (players != null) {
                connection.send(game(players));
            }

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

            while (running.get()) {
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
        long turnStart = System.currentTimeMillis();
        connection.send(table());
        connection.send(hand());
        while (state.isYourTurn()) {
            long remaining = remainingTurnMs(turnStart);
            if (remaining <= TURN_SAFETY_MS) {
                long version = state.getVersion();
                sendRandomDiscard(connection, state);
                connection.send(end());
                waitForUpdate(state, version);
                return;
            }
            long version = state.getVersion();
            ProtocolGameViewBuilder.FairView view = builder.build(state);
            if (view.self == null) {
                return;
            }
            Moves move = remaining >= SMART_REQUIRED_MS
                    ? strategy.determineMove(view.game, view.self)
                    : quickStrategy.determineMove(view.game, view.self);
            if (move == null) {
                sendRandomDiscard(connection, state);
                connection.send(end());
                waitForUpdate(state, version);
                return;
            }
            boolean sent = sendMove(connection, state, move);
            if (!sent) {
                sendRandomDiscard(connection, state);
                connection.send(end());
                waitForUpdate(state, version);
                return;
            }
            if (move.endTurn()) {
                connection.send(end());
                waitForUpdate(state, version);
                return;
            }
            waitForUpdate(state, version);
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

    private static void waitForUpdate(RemoteGameState state, long version) {
        long deadline = System.currentTimeMillis() + UPDATE_WAIT_MS;
        while (state.getVersion() == version && state.isYourTurn()) {
            if (System.currentTimeMillis() >= deadline) {
                break;
            }
            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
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
        System.setProperty("skipbo.rollout.ms", Long.toString(MOVE_BUDGET_MS));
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
        if (token == null || token.isBlank()) {
            return null;
        }
        String value = token.trim().toUpperCase(Locale.ROOT);
        if (value.equals("X")) {
            return null;
        }
        if (value.startsWith("SB")) {
            return new Card((Integer) null);
        }
        try {
            int number = Integer.parseInt(value);
            return new Card(number);
        } catch (NumberFormatException | ProtocolException e) {
            return null;
        }
    }
}

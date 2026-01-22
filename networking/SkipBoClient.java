package networking;

import Local.Model.Moves.CardMoves;
import Local.Model.Moves.Moves;
import Local.Model.Moves.StockMoves;
import Local.View.TuiViewAdvanced2;

import protocol.ProtocolCodec;
import protocol.ProtocolException;
import protocol.client.Chat;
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
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class SkipBoClient {
    private static final long TURN_POLL_MS = 40L;
    private static final long UPDATE_WAIT_MS = 1500L;
    private static final long TURN_BUDGET_MS = 30000L;
    private static final long TURN_SAFETY_MS = 1500L;
    private static final int MAX_TURN_ERRORS = 2;
    private static final long MIN_RENDER_NANOS = 80_000_000L;
    private static final AtomicLong LAST_RENDER_NANOS = new AtomicLong(0L);
    private static final AtomicLong LAST_RENDER_VERSION = new AtomicLong(-1L);

    public static void main(String[] args) {
        if (args.length < 3) {
            System.out.println("Usage: java networking.SkipBoClient <host> <port> <name> [players] [--bot] [--assume-stock]");
            return;
        }

        String host = args[0];
        int port;
        String name = args[2];
        Integer players = null;
        boolean assumeStockCounts = false;
        boolean botMode = false;

        try {
            port = Integer.parseInt(args[1]);
            for (int i = 3; i < args.length; i++) {
                String arg = args[i];
                if ("--assume-stock".equalsIgnoreCase(arg)) {
                    assumeStockCounts = true;
                    continue;
                }
                if ("--bot".equalsIgnoreCase(arg)) {
                    botMode = true;
                    continue;
                }
                if (players == null) {
                    players = Integer.parseInt(arg);
                } else {
                    System.out.println("Unexpected argument: " + arg);
                    return;
                }
            }
        } catch (NumberFormatException e) {
            System.out.println("Port (and players) must be numbers.");
            return;
        }

        if (!assumeStockCounts && isLocalHost(host)) {
            assumeStockCounts = true;
        }

        final boolean botEnabled = botMode;

        try (ClientConnection connection = new ClientConnection(host, port)) {
            RemoteGameState state = new RemoteGameState(name, assumeStockCounts);
            AtomicBoolean running = new AtomicBoolean(true);

            Feature[] features = parseFeatures("");
            connection.send(hello(name, features));
            if (!botMode && players != null) {
                connection.send(game(players));
            }

            Thread reader = new Thread(() -> {
                try {
                    String line;
                    while ((line = connection.readLine()) != null) {
                        boolean disconnectNotice = line.startsWith("ERROR" + protocol.Command.SEPERATOR + "103");
                        RemoteGameState.Update update = state.applyMessage(line);
                        if (disconnectNotice && state.isStarted() && state.getPlayers().size() > 1) {
                            connection.send(table());
                        }
                        if (update.notice != null) {
                            System.out.println(update.notice);
                        }
                        if (!botEnabled && update.shouldRender) {
                            maybeRender(state, name);
                        }
                    }
                } catch (IOException ignored) {
                    // Connection closed.
                } finally {
                    running.set(false);
                }
            }, "server-reader");
            reader.setDaemon(true);
            reader.start();

            if (botEnabled) {
                runBot(connection, state, name, players, running);
            } else {
                runHuman(connection, state, name, running);
            }
        } catch (IOException e) {
            System.out.println("Connection error: " + e.getMessage());
        }
    }

    private static void runHuman(ClientConnection connection, RemoteGameState state,
                                 String localName, AtomicBoolean running) {
        printHelp();
        Scanner scanner = new Scanner(System.in);
        while (running.get()) {
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine();
            if (line == null) {
                break;
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }

            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.equals("quit") || lower.equals("exit")) {
                break;
            }
            if (lower.equals("help")) {
                printHelp();
                continue;
            }
            if (lower.equals("table")) {
                connection.send(table());
                continue;
            }
            if (lower.equals("hand")) {
                connection.send(hand());
                continue;
            }
            if (lower.equals("chat")) {
                System.out.println("Usage: chat <message>");
                continue;
            }
            if (lower.startsWith("chat ")) {
                String message = line.substring(5).trim();
                if (message.isEmpty()) {
                    System.out.println("Usage: chat <message>");
                } else {
                    connection.send(chat(message));
                }
                continue;
            }
            if (lower.equals("end")) {
                connection.send(end());
                state.setLocalEvent("Turn ended. Waiting for next player.");
                if (state.isStarted()) {
                    maybeRender(state, localName);
                }
                continue;
            }
            if (lower.startsWith("game")) {
                Integer count = parseGameCount(lower);
                if (count != null) {
                    connection.send(game(count));
                }
                continue;
            }

            if (!state.isStarted()) {
                System.out.println("Game has not started yet.");
                continue;
            }
            if (!state.isYourTurn()) {
                System.out.println("Not your turn.");
                continue;
            }

            if (!handleMove(connection, state, line, localName)) {
                System.out.println("Invalid command. Type 'help' for options.");
            }
        }
    }

    private static void runBot(ClientConnection connection, RemoteGameState state, String localName,
                               Integer players, AtomicBoolean running) {
        if (players != null) {
            maybeRequestGame(connection, state, players);
        }

        while (running.get()) {
            if (state.isFinished()) {
                break;
            }
            if (state.isStarted() && state.isYourTurn()) {
                playTurn(connection, state, localName);
            }
            try {
                Thread.sleep(TURN_POLL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private static void playTurn(ClientConnection connection, RemoteGameState state, String localName) {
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
            Moves move = determineNaiveMove(state, localName);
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

    private static boolean handleMove(ClientConnection connection, RemoteGameState state,
                                      String line, String localName) {
        String[] parts = line.trim().toLowerCase(Locale.ROOT).split("\\s+");
        if (parts.length == 0) {
            return false;
        }

        if (parts[0].equals("s") || parts[0].equals("stock")) {
            if (parts.length < 2) {
                return false;
            }
            Integer buildIdx = parseIndex(parts[1], 1, RemoteGameState.BUILD_PILES);
            if (buildIdx == null) {
                return false;
            }
            StockPilePosition from = new StockPilePosition();
            NumberedPilePosition to = new NumberedPilePosition(
                    NumberedPilePosition.Pile.BUILDING_PILE,
                    buildIdx - 1
            );
            connection.send(play(from, to));
            return true;
        }

        if (parts[0].equals("h") || parts[0].equals("hand")) {
            if (parts.length < 3) {
                return false;
            }
            List<String> hand = state.getHand();
            Integer handIdx = parseIndex(parts[1], 1, hand.size());
            if (handIdx == null) {
                return false;
            }
            String cardValue = hand.get(handIdx - 1);
            Card card = parseCardToken(cardValue);
            if (card == null) {
                return false;
            }
            HandPosition from = new HandPosition(card);

            if (parts[2].equals("b") || parts[2].equals("build")) {
                if (parts.length < 4) {
                    return false;
                }
                Integer buildIdx = parseIndex(parts[3], 1, RemoteGameState.BUILD_PILES);
                if (buildIdx == null) {
                    return false;
                }
                NumberedPilePosition to = new NumberedPilePosition(
                        NumberedPilePosition.Pile.BUILDING_PILE,
                        buildIdx - 1
                );
                connection.send(play(from, to));
                return true;
            }

            if (parts[2].equals("d") || parts[2].equals("discard")) {
                if (parts.length < 4) {
                    return false;
                }
                Integer discardIdx = parseIndex(parts[3], 1, RemoteGameState.DISCARD_PILES);
                if (discardIdx == null) {
                    return false;
                }
                NumberedPilePosition to = new NumberedPilePosition(
                        NumberedPilePosition.Pile.DISCARD_PILE,
                        discardIdx - 1
                );
                connection.send(play(from, to));
                connection.send(end());
                state.setLocalEvent("Turn ended. Waiting for next player.");
                if (state.isStarted()) {
                    maybeRender(state, localName);
                }
                return true;
            }
        }

        if (parts[0].equals("d") || parts[0].equals("discard")) {
            if (parts.length < 3) {
                return false;
            }
            Integer discardIdx = parseIndex(parts[1], 1, RemoteGameState.DISCARD_PILES);
            if (discardIdx == null) {
                return false;
            }
            if (parts[2].equals("b") || parts[2].equals("build")) {
                if (parts.length < 4) {
                    return false;
                }
                Integer buildIdx = parseIndex(parts[3], 1, RemoteGameState.BUILD_PILES);
                if (buildIdx == null) {
                    return false;
                }
                NumberedPilePosition from = new NumberedPilePosition(
                        NumberedPilePosition.Pile.DISCARD_PILE,
                        discardIdx - 1
                );
                NumberedPilePosition to = new NumberedPilePosition(
                        NumberedPilePosition.Pile.BUILDING_PILE,
                        buildIdx - 1
                );
                connection.send(play(from, to));
                return true;
            }
        }

        return false;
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

    private static Integer parseIndex(String token, int min, int max) {
        try {
            int value = Integer.parseInt(token);
            if (value < min || value > max) {
                System.out.printf("Index must be between %d and %d.%n", min, max);
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            System.out.println("Not a number: " + token);
            return null;
        }
    }

    private static Integer parseGameCount(String input) {
        String[] parts = input.split("\\s+");
        if (parts.length < 2) {
            System.out.println("Usage: game <players>");
            return null;
        }
        try {
            int count = Integer.parseInt(parts[1]);
            if (count < 2 || count > 6) {
                System.out.println("Players must be between 2 and 6.");
                return null;
            }
            return count;
        } catch (NumberFormatException e) {
            System.out.println("Players must be a number.");
            return null;
        }
    }

    private static void printHelp() {
        System.out.println("Commands:");
        System.out.println("  s <build#>      - play stock top to build pile (1-4)");
        System.out.println("  h <idx> b <#>   - play hand card to build");
        System.out.println("  h <idx> d <#>   - discard hand card to a discard pile (1-4) and end turn");
        System.out.println("  d <idx> b <#>   - play top of discard pile to build");
        System.out.println("  table           - request table state from server");
        System.out.println("  hand            - refresh your hand");
        System.out.println("  chat <message>  - send a message to all clients");
        System.out.println("  game <players>  - request a game (2-6 players)");
        System.out.println("  help            - show this help");
        System.out.println("  quit            - exit client");
    }

    private static boolean isErrorEvent(String event) {
        String value = event == null ? "" : event.trim();
        return value.startsWith("Error ") || value.startsWith("Server error");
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

    private static String chat(String message) {
        return new Chat(message).transformToProtocolString();
    }

    private static Feature[] parseFeatures(String raw) {
        if (raw == null || raw.isBlank()) {
            return new Feature[0];
        }
        java.util.Set<Feature> features = new java.util.HashSet<>();
        for (char c : raw.toUpperCase(Locale.ROOT).toCharArray()) {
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
        String value = host.trim();
        if (value.isEmpty()) {
            return false;
        }
        try {
            InetAddress address = InetAddress.getByName(value);
            if (address.isAnyLocalAddress() || address.isLoopbackAddress()) {
                return true;
            }
            try {
                return NetworkInterface.getByInetAddress(address) != null;
            } catch (SocketException ignored) {
                return false;
            }
        } catch (IOException e) {
            String lowered = value.toLowerCase(Locale.ROOT);
            return lowered.equals("localhost");
        }
    }

    private static void maybeRender(RemoteGameState state, String localName) {
        if (state == null || !state.isStarted()) {
            return;
        }
        long now = System.nanoTime();
        long version = state.getVersion();
        long lastVersion = LAST_RENDER_VERSION.get();
        long lastAt = LAST_RENDER_NANOS.get();
        if (version != lastVersion || now - lastAt >= MIN_RENDER_NANOS) {
            TuiViewAdvanced2.printBoard(System.out, state, localName);
            LAST_RENDER_VERSION.set(version);
            LAST_RENDER_NANOS.set(now);
        }
    }

    private static Moves determineNaiveMove(RemoteGameState state, String localName) {
        RemoteGameState.PlayerView view = state.getPlayerView(localName);
        if (view == null) {
            return null;
        }
        RemoteGameState.BuildPileView[] piles = state.getBuildPiles();
        int[] expected = expectedBuildValues(piles);

        String stockTop = view.stockTop;
        if (stockTop != null) {
            for (int b = 0; b < expected.length; b++) {
                if (canPlaceToken(stockTop, expected[b])) {
                    return new StockMoves('s', b);
                }
            }
        }

        for (int d = 0; d < view.discardTops.length; d++) {
            String top = view.discardTops[d];
            if (top == null) {
                continue;
            }
            for (int b = 0; b < expected.length; b++) {
                if (canPlaceToken(top, expected[b])) {
                    return new CardMoves('d', d + 1, 'b', b);
                }
            }
        }

        List<String> hand = state.getHand();
        if (!hand.isEmpty()) {
            for (int h = 0; h < hand.size(); h++) {
                String token = hand.get(h);
                for (int b = 0; b < expected.length; b++) {
                    if (canPlaceToken(token, expected[b])) {
                        return new CardMoves('h', h + 1, 'b', b);
                    }
                }
            }
            int handIndex = pickDiscardCardIndex(hand);
            int discardIndex = pickDiscardPileIndex(state.getDiscardStacks(localName));
            return new CardMoves('h', handIndex, 'd', discardIndex);
        }

        return null;
    }

    private static int[] expectedBuildValues(RemoteGameState.BuildPileView[] piles) {
        int count = piles == null ? 0 : piles.length;
        int[] expected = new int[count];
        for (int i = 0; i < count; i++) {
            int size = piles[i] == null ? 0 : Math.max(0, piles[i].size);
            int next = size + 1;
            expected[i] = next > 12 ? 1 : next;
        }
        return expected;
    }

    private static boolean canPlaceToken(String token, int expected) {
        if (token == null) {
            return false;
        }
        String value = token.trim().toUpperCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("X")) {
            return false;
        }
        if (value.startsWith("SB")) {
            return true;
        }
        try {
            return Integer.parseInt(value) == expected;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static int pickDiscardCardIndex(List<String> hand) {
        int bestIdx = 1;
        int bestVal = Integer.MIN_VALUE;
        for (int i = 0; i < hand.size(); i++) {
            String token = hand.get(i);
            int val = discardValue(token);
            if (val > bestVal) {
                bestVal = val;
                bestIdx = i + 1;
            }
        }
        return bestIdx;
    }

    private static int discardValue(String token) {
        if (token == null) {
            return -100;
        }
        String value = token.trim().toUpperCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("X") || value.startsWith("SB")) {
            return -100;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return -100;
        }
    }

    private static int pickDiscardPileIndex(List<List<String>> stacks) {
        if (stacks == null || stacks.isEmpty()) {
            return 1;
        }
        int bestIdx = 1;
        int bestSize = stacks.get(0) == null ? 0 : stacks.get(0).size();
        for (int i = 1; i < stacks.size(); i++) {
            int size = stacks.get(i) == null ? 0 : stacks.get(i).size();
            if (size < bestSize) {
                bestSize = size;
                bestIdx = i + 1;
            }
        }
        return bestIdx;
    }

    private enum UpdateStatus {
        UPDATED,
        ERROR,
        TIMEOUT
    }
}

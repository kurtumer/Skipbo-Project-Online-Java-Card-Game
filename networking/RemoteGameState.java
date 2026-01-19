package networking;

import protocol.Command;
import protocol.server.Error;
import protocol.server.Hand;
import protocol.server.Play;
import protocol.server.Queue;
import protocol.server.Round;
import protocol.server.Start;
import protocol.server.Stock;
import protocol.server.Table;
import protocol.server.Turn;
import protocol.server.Welcome;
import protocol.server.Winner;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class RemoteGameState {
    public static final int BUILD_PILES = 4;
    public static final int DISCARD_PILES = 4;

    private final String localPlayer;
    private boolean started;
    private boolean queued;
    private List<String> players = new ArrayList<>();
    private final Map<String, PlayerState> playerStates = new HashMap<>();
    private final List<String> hand = new ArrayList<>();
    private final BuildPileState[] buildPiles = new BuildPileState[BUILD_PILES];
    private String currentTurn;
    private String lastMove;
    private String lastEvent;
    private long version;
    private boolean initializing;
    private boolean finished;
    private int initialStockExpected;
    private final Set<String> initialStockReceived = new HashSet<>();
    private boolean initialHandReceived;
    private boolean initialTurnReceived;

    public RemoteGameState(String localPlayer) {
        this.localPlayer = localPlayer;
        for (int i = 0; i < buildPiles.length; i++) {
            buildPiles[i] = new BuildPileState();
        }
    }

    public synchronized Update applyMessage(String line) {
        String[] parts = line.split(Pattern.quote(Command.SEPERATOR), -1);
        if (parts.length == 0) {
            return new Update(false, null);
        }
        String command = parts[0].trim().toUpperCase(Locale.ROOT);
        boolean changed = false;
        String notice = null;
        switch (command) {
            case Start.COMMAND:
                handleStart(parts);
                lastEvent = "Game started.";
                changed = true;
                notice = "Game started.";
                break;
            case Hand.COMMAND:
                handleHand(parts);
                changed = true;
                break;
            case Stock.COMMAND:
                handleStock(parts);
                changed = true;
                break;
            case Turn.COMMAND:
                handleTurn(parts);
                changed = true;
                break;
            case Play.COMMAND:
                handlePlay(parts);
                changed = true;
                break;
            case Table.COMMAND:
                handleTable(parts);
                changed = true;
                break;
            case Round.COMMAND:
                handleScores(parts);
                lastEvent = "Round finished.";
                changed = true;
                notice = "Round finished.";
                break;
            case Winner.COMMAND:
                handleScores(parts);
                finished = true;
                currentTurn = null;
                lastEvent = buildWinnerAnnouncement();
                changed = true;
                notice = lastEvent;
                break;
            case Queue.COMMAND:
                queued = true;
                lastEvent = "Waiting for more players.";
                notice = "Waiting for more players.";
                return buildUpdate(false, notice);
            case Welcome.COMMAND:
                return new Update(false, null);
            case Error.COMMAND:
                lastEvent = formatError(parts);
                notice = lastEvent;
                return buildUpdate(false, notice);
            default:
                return new Update(false, null);
        }
        if (changed) {
            version++;
        }
        return buildUpdate(changed, notice);
    }

    public synchronized boolean isStarted() {
        return started;
    }

    public synchronized boolean isFinished() {
        return finished;
    }

    public synchronized boolean isQueued() {
        return queued;
    }

    public synchronized String getCurrentTurn() {
        return currentTurn;
    }

    public synchronized String getLastMove() {
        return lastMove;
    }

    public synchronized String getLastEvent() {
        return lastEvent;
    }

    public synchronized void setLocalEvent(String event) {
        this.lastEvent = event;
    }

    public synchronized boolean isYourTurn() {
        return !finished && localPlayer != null && localPlayer.equals(currentTurn);
    }

    public synchronized List<String> getPlayers() {
        return new ArrayList<>(players);
    }

    public synchronized long getVersion() {
        return version;
    }

    public synchronized Integer getScore(String name) {
        PlayerState state = playerStates.get(name);
        return state == null ? null : state.score;
    }

    public synchronized Integer getStockCount(String name) {
        PlayerState state = playerStates.get(name);
        return state == null ? null : state.stockCount;
    }

    public synchronized List<List<String>> getDiscardStacks(String name) {
        PlayerState state = playerStates.get(name);
        List<List<String>> stacks = new ArrayList<>();
        if (state == null) {
            return stacks;
        }
        for (int i = 0; i < DISCARD_PILES; i++) {
            Deque<String> stack = state.discardStacks[i];
            List<String> copy = new ArrayList<>(stack);
            stacks.add(copy);
        }
        return stacks;
    }

    public synchronized PlayerView getPlayerView(String name) {
        PlayerState state = playerStates.get(name);
        if (state == null) {
            return null;
        }
        String[] discardTops = new String[DISCARD_PILES];
        for (int i = 0; i < DISCARD_PILES; i++) {
            discardTops[i] = peekDiscard(state, i);
        }
        return new PlayerView(state.name, state.stockTop, state.stockCount, discardTops, state.score);
    }

    public synchronized List<String> getHand() {
        return new ArrayList<>(hand);
    }

    public synchronized BuildPileView[] getBuildPiles() {
        BuildPileView[] copy = new BuildPileView[BUILD_PILES];
        for (int i = 0; i < BUILD_PILES; i++) {
            BuildPileState state = buildPiles[i];
            copy[i] = new BuildPileView(state.size, state.topToken);
        }
        return copy;
    }

    private void handleStart(String[] parts) {
        players.clear();
        playerStates.clear();
        hand.clear();
        currentTurn = null;
        queued = false;
        lastMove = null;
        lastEvent = null;
        initializing = true;
        finished = false;
        initialStockReceived.clear();
        initialHandReceived = false;
        initialTurnReceived = false;

        if (parts.length > 1 && !parts[1].isBlank()) {
            players.addAll(Arrays.asList(parts[1].split(Pattern.quote(Command.LIST_SEPERATOR))));
        }
        initialStockExpected = players.size();

        int initialStock = players.size() <= 4 ? 30 : 20;
        for (String name : players) {
            PlayerState state = new PlayerState(name);
            state.stockCount = initialStock;
            playerStates.put(name, state);
        }

        for (BuildPileState pile : buildPiles) {
            pile.reset();
        }

        started = true;
    }

    private void handleHand(String[] parts) {
        hand.clear();
        if (parts.length < 2 || parts[1].isBlank()) {
            return;
        }
        String[] cards = parts[1].split(Pattern.quote(Command.LIST_SEPERATOR));
        for (String card : cards) {
            if (!card.isBlank()) {
                hand.add(card.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (initializing) {
            initialHandReceived = true;
        }
    }

    private void handleStock(String[] parts) {
        if (parts.length < 3) {
            return;
        }
        String name = parts[1].trim();
        String top = parts[2].trim().toUpperCase(Locale.ROOT);
        PlayerState state = playerStates.get(name);
        if (state == null) {
            state = new PlayerState(name);
            playerStates.put(name, state);
        }
        if (top.equals("X")) {
            state.stockTop = null;
            state.stockCount = 0;
        } else {
            state.stockTop = top;
        }
        if (initializing) {
            initialStockReceived.add(name);
        }
    }

    private void handleTurn(String[] parts) {
        if (parts.length < 2) {
            return;
        }
        currentTurn = parts[1].trim();
        if (currentTurn.equals(localPlayer)) {
            lastEvent = "Your turn.";
        } else {
            lastEvent = "Waiting for " + currentTurn + ".";
        }
        if (initializing) {
            initialTurnReceived = true;
        }
    }

    private void handlePlay(String[] parts) {
        if (parts.length < 4) {
            return;
        }
        String playerName = parts[1].trim();
        lastMove = playerName + ": " + parts[2].trim() + " -> " + parts[3].trim();
        Position from = Position.parse(parts[2]);
        Position to = Position.parse(parts[3]);
        if (from == null || to == null) {
            return;
        }

        PlayerState state = playerStates.get(playerName);
        if (state == null) {
            return;
        }

        String cardToken = null;
        if (from.kind == Kind.HAND) {
            cardToken = from.card;
        } else if (from.kind == Kind.DISCARD) {
            cardToken = popDiscard(state, from.index);
        } else if (from.kind == Kind.STOCK) {
            cardToken = state.stockTop;
            if (state.stockCount != null && state.stockCount > 0) {
                state.stockCount = state.stockCount - 1;
            }
            state.stockTop = null;
        }

        if (to.kind == Kind.DISCARD) {
            if (cardToken != null && !cardToken.equals("X")) {
                pushDiscard(state, to.index, cardToken);
            }
        }

        if (to.kind == Kind.BUILD) {
            applyCardToBuild(to.index, cardToken);
        }
    }

    private void handleTable(String[] parts) {
        if (parts.length < 2) {
            return;
        }
        String[] buildTokens = parts[1].split(Pattern.quote(Command.VALUE_SEPERATOR));
        for (int i = 0; i < buildPiles.length; i++) {
            String token = i < buildTokens.length ? buildTokens[i].trim().toUpperCase(Locale.ROOT) : "X";
            applyBuildToken(i, token);
        }

        if (parts.length < 3 || parts[2].isBlank()) {
            return;
        }
        String[] playerDetails = parts[2].split(Pattern.quote(Command.LIST_SEPERATOR));
        for (String detail : playerDetails) {
            String[] fields = detail.split(Pattern.quote(Command.VALUE_SEPERATOR));
            if (fields.length < 2) {
                continue;
            }
            String name = fields[0].trim();
            PlayerState state = playerStates.computeIfAbsent(name, PlayerState::new);
            boolean hasStock = fields.length >= 2 + DISCARD_PILES;
            int discardStart = hasStock ? 2 : 1;
            if (hasStock) {
                String stock = fields[1].trim().toUpperCase(Locale.ROOT);
                if (stock.equals("X")) {
                    state.stockTop = null;
                } else {
                    state.stockTop = stock;
                }
            }
            resetDiscards(state);
            for (int i = 0; i < DISCARD_PILES; i++) {
                int fieldIndex = discardStart + i;
                if (fieldIndex >= fields.length) {
                    break;
                }
                String discard = fields[fieldIndex].trim().toUpperCase(Locale.ROOT);
                if (!discard.equals("X")) {
                    pushDiscard(state, i, discard);
                }
            }
        }
    }

    private void handleScores(String[] parts) {
        if (parts.length < 2 || parts[1].isBlank()) {
            return;
        }
        String[] scores = parts[1].split(Pattern.quote(Command.LIST_SEPERATOR));
        for (String scoreEntry : scores) {
            String[] fields = scoreEntry.split(Pattern.quote(Command.VALUE_SEPERATOR));
            if (fields.length < 2) {
                continue;
            }
            String name = fields[0].trim();
            PlayerState state = playerStates.get(name);
            if (state == null) {
                state = new PlayerState(name);
                playerStates.put(name, state);
            }
            try {
                state.score = Integer.parseInt(fields[1].trim());
            } catch (NumberFormatException ignored) {
                // Ignore bad score.
            }
        }
    }

    private void applyCardToBuild(int index, String cardToken) {
        if (index < 0 || index >= buildPiles.length) {
            return;
        }
        BuildPileState pile = buildPiles[index];
        if (pile.size < 0) {
            Integer number = parseCardNumber(cardToken);
            if (number != null) {
                pile.size = number;
                pile.topToken = normalizeBuildToken(cardToken, number);
            } else {
                pile.topToken = cardToken;
            }
            return;
        }
        int newSize = pile.size + 1;
        if (newSize >= 12) {
            pile.size = 0;
            pile.topToken = null;
            return;
        }
        pile.size = newSize;
        pile.topToken = normalizeBuildToken(cardToken, newSize);
    }

    private void applyBuildToken(int index, String token) {
        BuildPileState pile = buildPiles[index];
        if (token == null || token.equals("X")) {
            pile.size = 0;
            pile.topToken = null;
            return;
        }
        if (token.startsWith("SB")) {
            Integer number = parseCardNumber(token);
            if (number == null) {
                pile.size = -1;
                pile.topToken = token;
            } else {
                pile.size = number;
                pile.topToken = token;
            }
            return;
        }
        try {
            int number = Integer.parseInt(token);
            pile.size = number;
            pile.topToken = token;
        } catch (NumberFormatException e) {
            pile.size = -1;
            pile.topToken = token;
        }
    }

    private Integer parseCardNumber(String token) {
        if (token == null) {
            return null;
        }
        String value = token.trim().toUpperCase(Locale.ROOT);
        if (value.startsWith("SB")) {
            value = value.substring(2);
        }
        if (value.isEmpty()) {
            return null;
        }
        try {
            int number = Integer.parseInt(value);
            if (number < 1 || number > 12) {
                return null;
            }
            return number;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String normalizeBuildToken(String cardToken, int buildSize) {
        if (cardToken == null) {
            return String.valueOf(buildSize);
        }
        String value = cardToken.trim().toUpperCase(Locale.ROOT);
        if (value.startsWith("SB")) {
            return "SB" + buildSize;
        }
        return value;
    }

    private String formatError(String[] parts) {
        if (parts.length < 2) {
            return "Server error.";
        }
        return "Server error " + parts[1].trim();
    }

    private String buildWinnerAnnouncement() {
        if (players.isEmpty()) {
            return "Game finished.";
        }
        int bestScore = Integer.MIN_VALUE;
        List<String> winners = new ArrayList<>();
        for (String name : players) {
            PlayerState state = playerStates.get(name);
            int score = state != null && state.score != null ? state.score : 0;
            if (score > bestScore) {
                bestScore = score;
                winners.clear();
                winners.add(name);
            } else if (score == bestScore) {
                winners.add(name);
            }
        }
        if (winners.isEmpty()) {
            return "Game finished.";
        }
        if (winners.size() == 1) {
            return "Game finished. Winner: " + winners.get(0) + " (" + bestScore + ")";
        }
        return "Game finished. Winners: " + String.join(", ", winners) + " (" + bestScore + ")";
    }

    private Update buildUpdate(boolean changed, String notice) {
        boolean shouldRender = changed && !initializing;
        if (initializing && isInitialSyncReady()) {
            initializing = false;
            shouldRender = true;
        }
        return new Update(shouldRender, notice);
    }

    private boolean isInitialSyncReady() {
        if (!initializing) {
            return false;
        }
        if (!initialHandReceived || !initialTurnReceived) {
            return false;
        }
        return initialStockReceived.size() >= initialStockExpected;
    }

    public static final class Update {
        public final boolean shouldRender;
        public final String notice;

        public Update(boolean shouldRender, String notice) {
            this.shouldRender = shouldRender;
            this.notice = notice;
        }
    }

    public static final class PlayerView {
        public final String name;
        public final String stockTop;
        public final Integer stockCount;
        public final String[] discardTops;
        public final Integer score;

        private PlayerView(String name, String stockTop, Integer stockCount, String[] discardTops, Integer score) {
            this.name = name;
            this.stockTop = stockTop;
            this.stockCount = stockCount;
            this.discardTops = discardTops;
            this.score = score;
        }
    }

    public static final class BuildPileView {
        public final int size;
        public final String topToken;

        private BuildPileView(int size, String topToken) {
            this.size = size;
            this.topToken = topToken;
        }
    }

    private static final class BuildPileState {
        private int size;
        private String topToken;

        private void reset() {
            size = 0;
            topToken = null;
        }
    }

    private static final class PlayerState {
        private final String name;
        private Integer stockCount;
        private String stockTop;
        private Integer score;
        @SuppressWarnings("unchecked")
        private final Deque<String>[] discardStacks = new Deque[DISCARD_PILES];

        private PlayerState(String name) {
            this.name = name;
            for (int i = 0; i < DISCARD_PILES; i++) {
                discardStacks[i] = new ArrayDeque<>();
            }
        }
    }

    private enum Kind {
        HAND,
        STOCK,
        DISCARD,
        BUILD
    }

    private static final class Position {
        private final Kind kind;
        private final int index;
        private final String card;

        private Position(Kind kind, int index, String card) {
            this.kind = kind;
            this.index = index;
            this.card = card;
        }

        private static Position parse(String token) {
            if (token == null) {
                return null;
            }
            String trimmed = token.trim();
            if (trimmed.equalsIgnoreCase("S")) {
                return new Position(Kind.STOCK, -1, null);
            }
            if (trimmed.length() >= 2 && trimmed.charAt(1) == '.') {
                char prefix = Character.toUpperCase(trimmed.charAt(0));
                String value = trimmed.substring(2).trim();
                if (prefix == 'H') {
                    if (value.isEmpty()) {
                        return null;
                    }
                    return new Position(Kind.HAND, -1, value.toUpperCase(Locale.ROOT));
                }
                if (prefix == 'D' || prefix == 'B') {
                    try {
                        int idx = Integer.parseInt(value);
                        int limit = prefix == 'D' ? DISCARD_PILES : BUILD_PILES;
                        if (idx < 0 || idx >= limit) {
                            return null;
                        }
                        Kind kind = prefix == 'D' ? Kind.DISCARD : Kind.BUILD;
                        return new Position(kind, idx, null);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                }
            }
            return null;
        }
    }

    private void pushDiscard(PlayerState state, int index, String token) {
        if (state == null || index < 0 || index >= DISCARD_PILES) {
            return;
        }
        if (token == null || token.equals("X")) {
            return;
        }
        state.discardStacks[index].push(token.toUpperCase(Locale.ROOT));
    }

    private String popDiscard(PlayerState state, int index) {
        if (state == null || index < 0 || index >= DISCARD_PILES) {
            return null;
        }
        Deque<String> stack = state.discardStacks[index];
        if (stack.isEmpty()) {
            return null;
        }
        return stack.pop();
    }

    private String peekDiscard(PlayerState state, int index) {
        if (state == null || index < 0 || index >= DISCARD_PILES) {
            return null;
        }
        Deque<String> stack = state.discardStacks[index];
        return stack.isEmpty() ? null : stack.peek();
    }

    private void resetDiscards(PlayerState state) {
        if (state == null) {
            return;
        }
        for (Deque<String> stack : state.discardStacks) {
            stack.clear();
        }
    }
}

package networking;

import protocol.Command;
import protocol.ProtocolCodec;
import protocol.server.Chat;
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

    private static final String SEP = Pattern.quote(Command.SEPERATOR);
    private static final String LIST = Pattern.quote(Command.LIST_SEPERATOR);
    private static final String VALUE = Pattern.quote(Command.VALUE_SEPERATOR);

    private final String localPlayer;
    private final boolean assumeStockCounts;

    private boolean started;
    private boolean queued;
    private boolean finished;
    private boolean syncing;

    private final List<String> players = new ArrayList<>();
    private final Map<String, PlayerState> playerStates = new HashMap<>();
    private final List<String> hand = new ArrayList<>();
    private final int[] buildCounts = new int[BUILD_PILES];
    private final String[] buildTops = new String[BUILD_PILES];

    private String currentTurn;
    private String lastMove;
    private String lastEvent;
    private long version;

    private int expectedStockSync;
    private final Set<String> stockSynced = new HashSet<>();
    private boolean handSynced;
    private boolean turnSynced;

    /**
     * Constructor for the RemoteGameState class.
     *
     * @param localPlayer The name of the local player in the game.
     */
    public RemoteGameState(String localPlayer) {
        this(localPlayer, false);
    }

    /**
     * Constructor for the RemoteGameState class.
     *
     * @param localPlayer        The name of the local player in the game.
     * @param assumeStockCounts  A boolean indicating whether stock counts should be assumed.
     */
    public RemoteGameState(String localPlayer, boolean assumeStockCounts) {
        this.localPlayer = localPlayer;
        this.assumeStockCounts = assumeStockCounts;
        Arrays.fill(buildTops, null);
        Arrays.fill(buildCounts, 0);
    }

    /**
     * Applies a single server message to the local cached state.
     * This method is synchronized to keep state updates atomic across threads.
     *
     * @param line raw protocol line from the server
     * @return an {@link Update} describing whether a re-render is needed and any user-facing notice
     */
    public synchronized Update applyMessage(String line) {
        if (line == null) {
            return new Update(false, null);
        }
        String[] parts = line.split(SEP, -1);
        if (parts.length == 0) {
            return new Update(false, null);
        }
        // Normalize command token for consistent handling.
        String command = parts[0].trim().toUpperCase(Locale.ROOT);
        boolean changed = false;
        String notice = null;
        switch (command) {
            case Start.COMMAND -> {
                handleStart(parts);
                lastEvent = "Game started.";
                changed = true;
                notice = lastEvent;
            }
            case Hand.COMMAND -> {
                handleHand(parts);
                changed = true;
            }
            case Stock.COMMAND -> {
                handleStock(parts);
                changed = true;
            }
            case Turn.COMMAND -> {
                handleTurn(parts);
                changed = true;
            }
            case Play.COMMAND -> {
                handlePlay(parts);
                changed = true;
            }
            case Table.COMMAND -> {
                handleTable(parts);
                changed = true;
            }
            case Round.COMMAND -> {
                handleScores(parts);
                lastEvent = "Round ended.";
                changed = true;
                notice = lastEvent + " " + buildScoreSummary();
            }
            case Winner.COMMAND -> {
                handleScores(parts);
                finished = true;
                currentTurn = null;
                lastEvent = buildWinnerAnnouncement();
                changed = true;
                notice = lastEvent + " " + buildScoreSummary();
            }
            case Queue.COMMAND -> {
                queued = true;
                lastEvent = buildQueueNotice();
                notice = lastEvent;
                return buildUpdate(false, notice);
            }
            case Chat.COMMAND -> {
                notice = handleChat(parts);
                return buildUpdate(false, notice);
            }
            case Welcome.COMMAND -> {
                notice = handleWelcome(parts);
                return buildUpdate(false, notice);
            }
            case Error.COMMAND -> {
                String errorCode = extractErrorCode(parts);
                boolean errorChanged = handleErrorCode(errorCode);
                lastEvent = formatError(errorCode);
                notice = lastEvent;
                if (errorChanged) {
                    version++;
                }
                // Errors can be informational; update version only when state is changed.
                return buildUpdate(errorChanged, notice);
            }
            default -> {
                return new Update(false, null);
            }
        }
        // Version increments only when state mutations occurred.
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
        lastEvent = event;
    }

    /**
     * Determines if it is the local player's turn in the game.
     *
     * @return true if the game is not finished, the local player is set, and the local player
     *         matches the player whose turn it currently is; otherwise, false.
     */
    public synchronized boolean isYourTurn() {
        return !finished && localPlayer != null && localPlayer.equals(currentTurn);
    }

    public synchronized List<String> getPlayers() {
        return new ArrayList<>(players);
    }

    public synchronized long getVersion() {
        return version;
    }

    /**
     * Retrieves the score of a player by their name.
     * If the player does not exist in the game state, a default score of 0 is returned.
     *
     * @param name the name of the player whose score is to be retrieved
     * @return the score of the specified player, or 0 if the player is not found
     */
    public synchronized Integer getScore(String name) {
        PlayerState state = playerStates.get(name);
        return state == null ? 0 : state.score;
    }

    /**
     * Retrieves the discard stacks for a specified player by their name.
     * If the player does not exist in the current game state, an empty list is returned.
     *
     * @param name the name of the player whose discard stacks are to be retrieved
     * @return a list of lists representing the discard stacks of the specified player,
     *         where each inner list is a copy of the respective discard stack
     */
    public synchronized List<List<String>> getDiscardStacks(String name) {
        PlayerState state = playerStates.get(name);
        List<List<String>> stacks = new ArrayList<>();
        if (state == null) {
            return stacks;
        }
        for (int i = 0; i < DISCARD_PILES; i++) {
            stacks.add(new ArrayList<>(state.discardStacks[i]));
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
            copy[i] = new BuildPileView(buildCounts[i], buildTops[i]);
        }
        return copy;
    }

    private void handleStart(String[] parts) {
        Map<String, Integer> previousScores = new HashMap<>();
        if (started && !finished) {
            for (PlayerState state : playerStates.values()) {
                previousScores.put(state.name, state.score);
            }
        }

        players.clear();
        playerStates.clear();
        hand.clear();
        currentTurn = null;
        queued = false;
        lastMove = null;
        lastEvent = null;
        finished = false;

        syncing = true;
        stockSynced.clear();
        handSynced = false;
        turnSynced = false;

        if (parts.length > 1 && !parts[1].isBlank()) {
            players.addAll(Arrays.asList(parts[1].split(LIST)));
        }
        expectedStockSync = players.size();

        int startStock = assumeStockCounts ? startingStockCount(players.size()) : -1;
        for (String name : players) {
            PlayerState state = new PlayerState(name);
            state.stockCount = assumeStockCounts ? startStock : null;
            Integer prior = previousScores.get(name);
            if (prior != null) {
                state.score = prior;
            }
            playerStates.put(name, state);
        }

        Arrays.fill(buildTops, null);
        Arrays.fill(buildCounts, 0);
        started = true;
    }

    private void handleHand(String[] parts) {
        hand.clear();
        if (parts.length < 2 || parts[1].isBlank()) {
            return;
        }
        for (String card : parts[1].split(LIST)) {
            if (!card.isBlank()) {
                hand.add(card.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (syncing) {
            handSynced = true;
        }
    }

    private void handleStock(String[] parts) {
        if (parts.length < 3) {
            return;
        }
        String name = parts[1].trim();
        String top = parts[2].trim().toUpperCase(Locale.ROOT);
        PlayerState state = playerStates.computeIfAbsent(name, PlayerState::new);
        if (top.equals("X")) {
            state.stockTop = null;
            state.stockCount = 0;
        } else {
            state.stockTop = top;
            if (!assumeStockCounts) {
                state.stockCount = null;
            }
        }
        if (syncing) {
            stockSynced.add(name);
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
        if (syncing) {
            turnSynced = true;
        }
    }

    private void handlePlay(String[] parts) {
        if (parts.length < 4) {
            return;
        }
        String playerName = parts[1].trim();
        String fromToken = parts[2].trim();
        String toToken = parts[3].trim();
        lastMove = playerName + ": " + fromToken + " -> " + toToken;
        ProtocolCodec.PositionToken from = ProtocolCodec.parsePositionToken(fromToken);
        ProtocolCodec.PositionToken to = ProtocolCodec.parsePositionToken(toToken);
        if (from == null || to == null) {
            return;
        }
        if (from.kind == ProtocolCodec.PositionKind.DRAW || to.kind == ProtocolCodec.PositionKind.DRAW) {
            return;
        }
        PlayerState state = playerStates.get(playerName);
        if (state == null) {
            return;
        }

        String cardToken = null;
        if (from.kind == ProtocolCodec.PositionKind.HAND) {
            cardToken = from.cardToken;
        } else if (from.kind == ProtocolCodec.PositionKind.DISCARD) {
            cardToken = popDiscard(state, from.index);
        } else if (from.kind == ProtocolCodec.PositionKind.STOCK) {
            cardToken = state.stockTop;
            if (state.stockCount != null && state.stockCount > 0) {
                state.stockCount = state.stockCount - 1;
            }
            state.stockTop = null;
        }

        if (to.kind == ProtocolCodec.PositionKind.DISCARD) {
            pushDiscard(state, to.index, cardToken);
        }

        if (to.kind == ProtocolCodec.PositionKind.BUILD) {
            applyBuildPlay(to.index, cardToken);
        }
    }

    private void handleTable(String[] parts) {
        if (parts.length < 2) {
            return;
        }
        String[] buildTokens = parts[1].split(VALUE);
        for (int i = 0; i < BUILD_PILES; i++) {
            String token = i < buildTokens.length ? buildTokens[i].trim().toUpperCase(Locale.ROOT) : "X";
            setBuildToken(i, token);
        }

        if (parts.length < 3 || parts[2].isBlank()) {
            return;
        }
        String[] playerDetails = parts[2].split(LIST);
        List<String> tablePlayers = new ArrayList<>();
        for (String detail : playerDetails) {
            String[] fields = detail.split(VALUE);
            if (fields.length < 2) {
                continue;
            }
            String name = fields[0].trim();
            if (!name.isEmpty()) {
                tablePlayers.add(name);
            }
            PlayerState state = playerStates.computeIfAbsent(name, PlayerState::new);
            String stock = fields[1].trim().toUpperCase(Locale.ROOT);
            boolean stockEmpty = stock.equals("X");
            state.stockTop = stockEmpty ? null : stock;
            if (stockEmpty) {
                state.stockCount = 0;
            }
            resetDiscards(state);
            for (int i = 0; i < DISCARD_PILES; i++) {
                int fieldIndex = 2 + i;
                if (fieldIndex >= fields.length) {
                    break;
                }
                String discard = fields[fieldIndex].trim().toUpperCase(Locale.ROOT);
                pushDiscard(state, i, discard);
            }
        }
        if (!tablePlayers.isEmpty()) {
            players.clear();
            players.addAll(tablePlayers);
            playerStates.keySet().retainAll(new HashSet<>(tablePlayers));
            if (currentTurn != null && !tablePlayers.contains(currentTurn)) {
                currentTurn = null;
            }
        }
    }

    private void handleScores(String[] parts) {
        if (parts.length < 2 || parts[1].isBlank()) {
            return;
        }
        String[] scores = parts[1].split(LIST);
        List<String> scoreNames = new ArrayList<>();
        for (String scoreEntry : scores) {
            String[] fields = scoreEntry.split(VALUE);
            if (fields.length < 2) {
                continue;
            }
            String name = fields[0].trim();
            if (!name.isEmpty()) {
                scoreNames.add(name);
            }
            PlayerState state = playerStates.computeIfAbsent(name, PlayerState::new);
            try {
                state.score = Integer.parseInt(fields[1].trim());
            } catch (NumberFormatException ignored) {
                // Ignore bad score.
            }
        }
        if (!scoreNames.isEmpty()) {
            if (players.isEmpty()) {
                players.addAll(scoreNames);
            } else {
                for (String name : scoreNames) {
                    if (!players.contains(name)) {
                        players.add(name);
                    }
                }
            }
        }
    }

    private void applyBuildPlay(int index, String cardToken) {
        if (index < 0 || index >= BUILD_PILES) {
            return;
        }
        int next = buildCounts[index] + 1;
        if (next >= 12) {
            buildCounts[index] = 0;
            buildTops[index] = null;
            return;
        }
        buildCounts[index] = next;
        buildTops[index] = normalizeBuildToken(cardToken, next);
    }

    private void setBuildToken(int index, String token) {
        if (index < 0 || index >= BUILD_PILES) {
            return;
        }
        if (token == null || token.isBlank() || token.equals("X")) {
            buildCounts[index] = 0;
            buildTops[index] = null;
            return;
        }
        buildTops[index] = token.toUpperCase(Locale.ROOT);
        buildCounts[index] = parseBuildCount(buildTops[index]);
    }

    private int parseBuildCount(String token) {
        if (token == null) {
            return 0;
        }
        String value = token.trim().toUpperCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("X")) {
            return 0;
        }
        if (value.startsWith("SB")) {
            value = value.substring(2);
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return 0;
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

    private String extractErrorCode(String[] parts) {
        if (parts.length < 2) {
            return null;
        }
        String code = parts[1].trim();
        return code.isEmpty() ? null : code;
    }

    private boolean handleErrorCode(String code) {
        if (!"103".equals(code)) {
            return false;
        }
        if (localPlayer != null && players.size() == 2) {
            String other = null;
            for (String name : players) {
                if (!name.equals(localPlayer)) {
                    other = name;
                    break;
                }
            }
            if (other != null) {
                players.remove(other);
                playerStates.remove(other);
                if (currentTurn != null && currentTurn.equals(other)) {
                    currentTurn = null;
                }
                return true;
            }
        }
        return false;
    }

    private String formatError(String code) {
        if (code == null) {
            return "Server error.";
        }
        String message = switch (code) {
            case "001" -> "Invalid player name";
            case "002" -> "Name already in use";
            case "103" -> "Player disconnected";
            case "204" -> "Invalid command";
            case "205" -> "Command not allowed";
            case "206" -> "Invalid move";
            default -> null;
        };
        if (message == null) {
            return "Error " + code;
        }
        return "Error " + code + " (" + message + ")";
    }

    private String buildWinnerAnnouncement() {
        if (players.isEmpty()) {
            return "Game over.";
        }
        int bestScore = Integer.MIN_VALUE;
        List<String> winners = new ArrayList<>();
        for (String name : players) {
            PlayerState state = playerStates.get(name);
            int score = state != null ? state.score : 0;
            if (score > bestScore) {
                bestScore = score;
                winners.clear();
                winners.add(name);
            } else if (score == bestScore) {
                winners.add(name);
            }
        }
        if (winners.isEmpty()) {
            return "Game over.";
        }
        if (winners.size() == 1) {
            return "Game over. Winner: " + winners.get(0) + " (" + bestScore + ")";
        }
        return "Game over. Winners: " + String.join(", ", winners) + " (" + bestScore + ")";
    }

    private String buildScoreSummary() {
        if (players.isEmpty()) {
            return "Scores:";
        }
        StringBuilder sb = new StringBuilder("Scores:");
        for (String name : players) {
            PlayerState state = playerStates.get(name);
            int score = state != null ? state.score : 0;
            sb.append(' ').append(name).append('.').append(score);
        }
        return sb.toString();
    }

    private String handleWelcome(String[] parts) {
        if (parts.length < 2) {
            return null;
        }
        String name = parts[1].trim();
        if (name.isEmpty()) {
            return null;
        }
        if (!players.contains(name) && !started) {
            players.add(name);
        }
        playerStates.computeIfAbsent(name, PlayerState::new);
        if (!started && !name.equals(localPlayer)) {
            lastEvent = name + " connected.";
            return lastEvent;
        }
        return null;
    }

    private String handleChat(String[] parts) {
        if (parts.length < 3) {
            return null;
        }
        String name = parts[1].trim();
        String message = String.join(Command.SEPERATOR, Arrays.copyOfRange(parts, 2, parts.length));
        if (name.isEmpty() || message.isBlank()) {
            return null;
        }
        return name + ": " + message;
    }

    private String buildQueueNotice() {
        if (players.isEmpty()) {
            return "Waiting for more players.";
        }
        return "Waiting for more players (" + players.size() + " connected).";
    }

    private Update buildUpdate(boolean changed, String notice) {
        boolean shouldRender = changed && !syncing;
        if (syncing && isSyncReady()) {
            syncing = false;
            shouldRender = true;
        }
        return new Update(shouldRender, notice);
    }

    private boolean isSyncReady() {
        if (!syncing) {
            return false;
        }
        if (!handSynced || !turnSynced) {
            return false;
        }
        return stockSynced.size() >= expectedStockSync;
    }

    private int startingStockCount(int playerCount) {
        return playerCount <= 4 ? 30 : 20;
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

    private void pushDiscard(PlayerState state, int index, String token) {
        if (state == null || index < 0 || index >= DISCARD_PILES) {
            return;
        }
        if (token == null) {
            return;
        }
        String value = token.trim().toUpperCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("X")) {
            return;
        }
        state.discardStacks[index].push(value);
    }

    private String popDiscard(PlayerState state, int index) {
        if (state == null || index < 0 || index >= DISCARD_PILES) {
            return null;
        }
        Deque<String> stack = state.discardStacks[index];
        return stack.isEmpty() ? null : stack.pop();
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

    private static final class PlayerState {
        private final String name;
        private Integer stockCount;
        private String stockTop;
        private int score;
        @SuppressWarnings("unchecked")
        private final Deque<String>[] discardStacks = new Deque[DISCARD_PILES];

        private PlayerState(String name) {
            this.name = name;
            for (int i = 0; i < DISCARD_PILES; i++) {
                discardStacks[i] = new ArrayDeque<>();
            }
        }
    }
}

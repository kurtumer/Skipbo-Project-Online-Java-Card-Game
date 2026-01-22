package Local.Model;

import Local.Model.Moves.CardMoves;
import Local.Model.Moves.Moves;
import Local.Model.Moves.StockMoves;
import Local.Model.Players.Player;
import Local.Model.exceptions.*;
import Local.Model.piles.BuildPile;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.DrawPile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Objects;
import java.util.List;
import java.util.Map;
import java.util.HashMap;


public class Game {
    public static final int WINNING_SCORE = 500;
    private static final int ROUND_WIN_POINTS = 25;
    private static final int STOCK_CARD_POINTS = 5;
    private static final int MAX_ROUNDS = readIntProperty("skipbo.match.rounds", 0);

    private int currentPlayerIndex;
    private List<Player> players;
    private Map<Player, Integer> scores;
    private boolean roundScored;
    private RoundResult lastRoundResult;
    private int completedRounds;

    private Board board;
    private long stateVersion;
    private long progressVersion;

    public Game(List<Player> players) {
        if (players == null || players.size() < 2 || players.size() > 6) {
            throw new IllegalNumberOfPlayersException("Game needs 2–6 players");
        }

        this.players = new ArrayList<>(players);

        scores = new HashMap<>();
        for (Player player : players) {
            scores.put(player, 0);
        }

        this.completedRounds = 0;
        startNewRound(null);
    }

    private Game(List<Player> players, Board board, int currentPlayerIndex) {
        this(players, board, currentPlayerIndex, null);
    }

    private Game(List<Player> players, Board board, int currentPlayerIndex, Map<String, Integer> scoreByName) {
        if (players == null || players.size() < 2 || players.size() > 6) {
            throw new IllegalNumberOfPlayersException("Game needs 2–6 players");
        }
        this.players = new ArrayList<>(players);
        this.board = Objects.requireNonNull(board, "board");
        this.currentPlayerIndex = Math.max(0, Math.min(currentPlayerIndex, this.players.size() - 1));
        this.scores = new HashMap<>();
        for (Player player : this.players) {
            int score = 0;
            if (scoreByName != null) {
                score = scoreByName.getOrDefault(player.getName(), 0);
            }
            this.scores.put(player, score);
        }
        this.roundScored = false;
        this.lastRoundResult = null;
        this.completedRounds = 0;
    }

    public static Game createSimulation(List<Player> players, Board board, int currentPlayerIndex) {
        return new Game(players, board, currentPlayerIndex);
    }

    public static Game createSimulation(List<Player> players, Board board, int currentPlayerIndex,
                                        Map<String, Integer> scoreByName) {
        return new Game(players, board, currentPlayerIndex, scoreByName);
    }

    public BuildPile getBuildPile(int index) {
        return board.getBuildPile(index);
    }

    /**
     * Determines whether the current round is over.
     *
     * @return true if the current player's stock pile is empty, indicating that the game is over; false otherwise.
     */

    public boolean gameOver() {
        return players.get(currentPlayerIndex).getStockPile().isEmpty();
    }

    /**
     * Retrieves the player whose turn it currently is in the game.
     *
     * @return the player object representing the current player.
     */
    public Player getCurrentPlayer() {
        return players.get(currentPlayerIndex);
    }

    /**
     * Applies a single move to the board and returns the result.
     */

    public MoveResult applyMove(Moves move, Player p) {
        Objects.requireNonNull(p, "player");

        if (move == null) {
            return MoveResult.endTurn("Turn ended.");
        }

        try {
            // ---------- Stock -> Build ----------
            if (move instanceof StockMoves sm) {
                int b = sm.getBuildIndex(); // 0-based
                BuildPile buildPile = getBuildPileChecked(b);

                Card top = p.getStockPile().peekTopCard();
                if (top == null) {
                    throw new IllegalMoveException("Stock pile is empty.");
                }

                if (!buildPile.canPlaceCard(top)) {
                    throw new IllegalMoveException("Cannot place stock card on build pile " + (b + 1) + ".");
                }

                if (!board.putCard(b, top)) {
                    throw new IllegalMoveException("Move rejected by build pile.");
                }
                p.getStockPile().playCard();
                markProgress();
                return MoveResult.applied(false);
            }

            // ---------- Hand/Discard moves ----------
            if (move instanceof CardMoves cm) {
                char from = cm.getFromPile();
                char to = cm.getToPile();

                switch (from) {
                    case 'h': {
                        validateHandIndex(p, cm.getFromIndex());
                        if (to == 'd') {
                            validateDiscardIndex(p, cm.getToIndex());
                            Card c = p.getHand().takeCard(cm.getFromIndex());
                            p.getDiscardPile(cm.getToIndex()).discard(c);
                            markProgress();
                            return MoveResult.applied(true);
                        }

                        if (to == 'b') {
                            int buildIndex = cm.getToIndex();
                            BuildPile buildPile = getBuildPileChecked(buildIndex);
                            Card peek = p.getHand().getCard(cm.getFromIndex());

                            if (!buildPile.canPlaceCard(peek)) {
                                throw new IllegalMoveException("Cannot place that card on build pile " + (buildIndex + 1) + ".");
                            }

                            if (!board.putCard(buildIndex, peek)) {
                                throw new IllegalMoveException("Move rejected by build pile.");
                            }
                            p.getHand().takeCard(cm.getFromIndex());
                            markProgress();
                            return MoveResult.applied(false);
                        }

                        throw new InvalidMoveException("Unknown target pile: " + to);
                    }
                    case 'd': {
                        validateDiscardIndex(p, cm.getFromIndex());
                        DiscardPile dp = p.getDiscardPile(cm.getFromIndex());
                        if (to != 'b') {
                            throw new InvalidMoveException("Unknown target pile: " + to);
                        }
                        int buildIndex = cm.getToIndex();
                        BuildPile buildPile = getBuildPileChecked(buildIndex);

                        Card top = dp.peekTopCard();
                        if (top == null) {
                            throw new IllegalMoveException("Discard pile " + cm.getFromIndex() + " is empty.");
                        }

                        if (!buildPile.canPlaceCard(top)) {
                            throw new IllegalMoveException("Cannot place discard card on build pile " + (buildIndex + 1) + ".");
                        }

                        if (!board.putCard(buildIndex, top)) {
                            throw new IllegalMoveException("Move rejected by build pile.");
                        }
                        dp.takeTop();
                        markProgress();
                        return MoveResult.applied(false);
                    }
                    default:
                        throw new InvalidMoveException("Unknown source pile: " + from);
                }
            }
        } catch (InvalidMoveException | IllegalMoveException e) {
            return MoveResult.illegal(e.getMessage());
        } catch (RuntimeException e) {
            return MoveResult.illegal("Move failed: " + e.getMessage());
        }

        return MoveResult.illegal("Unknown move.");
    }

    public Board getBoard() {
        return this.board;
    }

    public List<Player> getPlayers() {
        return players;
    }

    public int getCurrentPlayerIndex() {
        return currentPlayerIndex;
    }

    public void advanceTurn() {
        if (players.isEmpty()) {
            return;
        }
        currentPlayerIndex = (currentPlayerIndex + 1) % players.size();
        markStateChange();
    }

    public void startNewRound(Player startingPlayer) {
        this.board = new Board(new DrawPile());
        for (Player player : players) {
            player.resetForNewRound();
        }
        dealInitialCards();

        if (startingPlayer != null) {
            int idx = players.indexOf(startingPlayer);
            currentPlayerIndex = idx >= 0 ? idx : 0;
        } else {
            currentPlayerIndex = 0;
        }

        roundScored = false;
        lastRoundResult = null;
        markProgress();
    }

    /** Executes a single player's turn. */
    public void playOneTurn() {
        if (gameOver()) {
            return;
        }
        Player currentPlayer = getCurrentPlayer();
        currentPlayer.makeMove(this);
        if (!gameOver()) {
            advanceTurn();
        }
    }

    /** Plays a full round and returns the scoring result. */
    public RoundResult playRound() {
        while (!gameOver()) {
            playOneTurn();
        }
        return finishRound();
    }

    /** Plays rounds until a player reaches the winning score. */
    public Player playMatch() {
        while (!isMatchOver()) {
            RoundResult result = playRound();
            if (!isMatchOver()) {
                startNewRound(result.getWinner());
            }
        }
        return getMatchWinner();
    }

    public RoundResult finishRound() {
        if (!gameOver()) {
            throw new RoundNotOverException("Round is not over yet");
        }
        return scoreRound(getCurrentPlayer());
    }

    public RoundResult resolveStalemate() {
        return scoreRound(pickStalemateWinner());
    }

    public boolean isMatchOver() {
        if (isRoundLimitReached()) {
            return true;
        }
        return getMatchWinner() != null;
    }

    public Player getMatchWinner() {
        if (isRoundLimitReached()) {
            return pickBestScoreWinner();
        }
        Player winner = null;
        int bestScore = WINNING_SCORE;
        for (Map.Entry<Player, Integer> entry : scores.entrySet()) {
            int score = entry.getValue();
            if (score >= WINNING_SCORE && (winner == null || score > bestScore)) {
                winner = entry.getKey();
                bestScore = score;
            }
        }
        return winner;
    }

    public int getScore(Player player) {
        return scores.getOrDefault(player, 0);
    }

    public Map<Player, Integer> getScores() {
        return Collections.unmodifiableMap(scores);
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public long getProgressVersion() {
        return progressVersion;
    }

    private Card drawCardOrThrow() {
        Card card = board.draw();
        if (card == null) {
            throw new NoCardsLeftException("No cards left in the draw pile");
        }
        return card;
    }

    public void refillHand(Player player) {
        int drawnCount = 0;
        while (player.getHand().size() < 5) {
            Card drawn = board.draw();
            if (drawn == null) {
                break;
            }
            player.getHand().draw(drawn);
            drawnCount++;
        }
        if (drawnCount > 0) {
            markProgress();
        }
    }

    private void dealInitialCards() {
        int cardsToHandout = players.size() <= 4 ? 30 : 20;// 30 : 20
        for (int i = 0; i < cardsToHandout; i++) {
            for (Player player : players) {
                player.getStockPile().draw(drawCardOrThrow());
            }
        }
        for (int i = 0; i < 5; i++) {
            for (Player player : players) {
                player.getHand().draw(drawCardOrThrow());
            }
        }
    }

    private int calculateRoundScore(Player winner) {
        int points = ROUND_WIN_POINTS;
        for (Player player : players) {
            if (player == winner) {
                continue;
            }
            points += player.getStockPile().size() * STOCK_CARD_POINTS;
        }
        return points;
    }

    private Player pickStalemateWinner() {
        Player best = null;
        int bestStock = Integer.MAX_VALUE;
        for (Player player : players) {
            int stockSize = player.getStockPile().size();
            if (stockSize < bestStock) {
                bestStock = stockSize;
                best = player;
            }
        }
        if (best == null && !players.isEmpty()) {
            return players.get(0);
        }
        return best;
    }

    private RoundResult scoreRound(Player winner) {
        if (roundScored && lastRoundResult != null) {
            return lastRoundResult;
        }
        int points = calculateRoundScore(winner);
        addScore(winner, points);
        if (!roundScored) {
            completedRounds++;
        }
        roundScored = true;
        lastRoundResult = new RoundResult(winner, points, getScore(winner));
        return lastRoundResult;
    }

    private boolean isRoundLimitReached() {
        return MAX_ROUNDS > 0 && completedRounds >= MAX_ROUNDS;
    }

    private Player pickBestScoreWinner() {
        Player winner = null;
        int bestScore = Integer.MIN_VALUE;
        for (Map.Entry<Player, Integer> entry : scores.entrySet()) {
            int score = entry.getValue();
            if (winner == null || score > bestScore) {
                winner = entry.getKey();
                bestScore = score;
            }
        }
        return winner;
    }

    private void addScore(Player player, int points) {
        scores.put(player, getScore(player) + points);
    }

    private void markProgress() {
        progressVersion++;
        stateVersion++;
    }

    private void markStateChange() {
        stateVersion++;
    }

    private BuildPile getBuildPileChecked(int index) {
        if (index < 0 || index >= Board.BUILD_PILE_COUNT) {
            throw new InvalidMoveException("Build pile index out of range: " + (index + 1));
        }
        return getBuildPile(index);
    }

    private void validateHandIndex(Player player, int index) {
        if (player.getHand().isEmpty()) {
            throw new IllegalMoveException("Hand is empty.");
        }
        if (index < 1 || index > player.getHand().size()) {
            throw new InvalidMoveException("Hand index out of range: " + index);
        }
    }

    private void validateDiscardIndex(Player player, int index) {
        if (index < 1 || index > player.SIZE) {
            throw new InvalidMoveException("Discard pile index out of range: " + index);
        }
    }

    private static int readIntProperty(String key, int defaultValue) {
        String value = System.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static final class RoundResult {
        private final Player winner;
        private final int pointsAwarded;
        private final int totalScore;

        private RoundResult(Player winner, int pointsAwarded, int totalScore) {
            this.winner = winner;
            this.pointsAwarded = pointsAwarded;
            this.totalScore = totalScore;
        }

        public Player getWinner() {
            return winner;
        }

        public int getPointsAwarded() {
            return pointsAwarded;
        }

        public int getTotalScore() {
            return totalScore;
        }
    }

    public static final class MoveResult {
        private final boolean applied;
        private final boolean endTurn;
        private final String message;

        private MoveResult(boolean applied, boolean endTurn, String message) {
            this.applied = applied;
            this.endTurn = endTurn;
            this.message = message;
        }

        public static MoveResult applied(boolean endTurn) {
            return new MoveResult(true, endTurn, null);
        }

        public static MoveResult illegal(String message) {
            return new MoveResult(false, false, message);
        }

        public static MoveResult endTurn(String message) {
            return new MoveResult(false, true, message);
        }

        public boolean isApplied() {
            return applied;
        }

        public boolean isEndTurn() {
            return endTurn;
        }

        public String getMessage() {
            return message;
        }
    }
}

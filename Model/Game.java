package Model;

import Model.Card;
import Model.Moves.CardMoves;
import Model.Moves.Moves;
import Model.Moves.StockMoves;
import Model.Players.Player;
import Model.piles.BuildPile;
import Model.piles.DiscardPile;
import Model.piles.DrawPile;

import java.util.ArrayList;
import java.util.Objects;
import java.util.List;
import java.util.Map;
import java.util.HashMap;


public class Game {

    private int currentPlayerIndex;
    private List<Player> players;
    private Map<Player, Integer> scores;

    private Board board;

    public Game(List<Player> players) {
        if (players == null || players.size() < 2 || players.size() > 6) {
            throw new IllegalArgumentException("Game needs 2–6 players");
        }

        // Generate and shuffle cards
        this.board = new Board(new DrawPile());// Assuming generateDrawPile() creates a full Skip-Bo deck

        this.players = new ArrayList<>(players);

        this.currentPlayerIndex = 0;

        // Initialize scores, discard piles, and stock piles
        scores = new HashMap<>();

        // Assign initial tiles to each player
        int cardsToHandout = players.size() <= 4 ? 30 : 20;
        for (Player player : players) {
            scores.put(player, 0);

            //Initialize plyers stock Pile
            for (int i = 0; i < cardsToHandout; i++) {
                player.getStockPile().draw(drawCardOrThrow());
            }
            // Initialize player's hand
            for (int i = 0; i < 5; i++) {
                player.getHand().draw(drawCardOrThrow());
            }
        }
    }

    public BuildPile getBuildPile(int index) {
        return board.getBuildPile(index);
    }

    public void startGame() {
        boolean continueGame = true;
        while (continueGame) {
            //reset();
            play();
            //System.out.println("\n> Play another time? (y/n)?");
            //continueGame = TextIO.getBoolean();
        }
    }

    public void play() {
        //sout board + player cards and other players stock and discard piles
        while (!gameOver()) {
            playOneTurn();
        }
    }

    /**
     * Determines whether the game is over.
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

    //TODO: rewrite a bit based on new implemented methods for validation
    //TODO: Also mb keep chars in the TUI and here keep the logic?
    public MoveResult applyMove(Moves move, Player p) {
        Objects.requireNonNull(p, "player");

        if (move == null) {
            return MoveResult.endTurn("Turn ended.");
        }

        try {
            // ---------- Stock -> Build ----------
            if (move instanceof StockMoves sm) {
                int b = sm.getBuildIndex(); // 0-based
                BuildPile buildPile = getBuildPile(b);

                Card top = p.getStockPile().peekTopCard();
                if (top == null) {
                    return MoveResult.illegal("Stock pile is empty.");
                }

                if (!buildPile.canPlaceCard(top)) {
                    return MoveResult.illegal("Cannot place stock card on build pile " + (b + 1) + ".");
                }

                Card c = p.getStockPile().playCard();
                if (!board.putCard(b, c)) {
                    return MoveResult.illegal("Move rejected by build pile.");
                }
                return MoveResult.applied(false);
            }

            // ---------- Hand/Discard moves ----------
            if (move instanceof CardMoves cm) {
                char from = cm.getFromPile();
                char to = cm.getToPile();

                switch (from) {
                    case 'h': {
                        if (to == 'd') {
                            Card c = p.getHand().takeCard(cm.getFromIndex());
                            p.getDiscardPile(cm.getToIndex()).discard(c);
                            return MoveResult.applied(true);
                        }

                        if (to == 'b') {
                            int buildIndex = cm.getToIndex();
                            BuildPile buildPile = getBuildPile(buildIndex);
                            Card peek = p.getHand().getCard(cm.getFromIndex());

                            if (!buildPile.canPlaceCard(peek)) {
                                return MoveResult.illegal("Cannot place that card on build pile " + (buildIndex + 1) + ".");
                            }

                            Card c = p.getHand().takeCard(cm.getFromIndex());
                            if (!board.putCard(buildIndex, c)) {
                                return MoveResult.illegal("Move rejected by build pile.");
                            }
                            return MoveResult.applied(false);
                        }

                        return MoveResult.illegal("Unknown target pile: " + to);
                    }
                    case 'd': {
                        DiscardPile dp = p.getDiscardPile(cm.getFromIndex());
                        int buildIndex = cm.getToIndex();
                        BuildPile buildPile = getBuildPile(buildIndex);

                        Card top = dp.peekTopCard();
                        if (top == null) {
                            return MoveResult.illegal("Discard pile " + cm.getFromIndex() + " is empty.");
                        }

                        if (!buildPile.canPlaceCard(top)) {
                            return MoveResult.illegal("Cannot place discard card on build pile " + (buildIndex + 1) + ".");
                        }

                        Card c = dp.takeTop();
                        if (!board.putCard(buildIndex, c)) {
                            return MoveResult.illegal("Move rejected by build pile.");
                        }
                        return MoveResult.applied(false);
                    }
                    default:
                        return MoveResult.illegal("Unknown source pile: " + from);
                }
            }
        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            return MoveResult.illegal(e.getMessage());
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

    /** Executes a single player's turn. */
    public void playOneTurn() {
        if (gameOver()) {
            return;
        }
        Player currentPlayer = getCurrentPlayer();
        currentPlayer.makeMove(this);
        if (!gameOver()) {
            currentPlayerIndex = (currentPlayerIndex + 1) % players.size();
        }
    }

    private Card drawCardOrThrow() {
        Card card = board.draw();
        if (card == null) {
            throw new IllegalStateException("No cards left in the draw pile");
        }
        return card;
    }

    public void refillHand(Player player) {
        while (player.getHand().size() < 5) {
            Card drawn = board.draw();
            if (drawn == null) {
                break;
            }
            player.getHand().draw(drawn);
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

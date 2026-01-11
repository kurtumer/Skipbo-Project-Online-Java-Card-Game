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
     * Method that applies moves to the board
     * @param moves
     */

    //TODO: rewrite a bit based on new implemented methods for validation
    //TODO: Also mb keep chars in the TUI and here keep the logic?
    public void applyMoves(List<Moves> moves, Player p) {
        Objects.requireNonNull(p, "player");
        for (Moves move : moves) {

            // null = stop (no move)
            if (move == null) return;

            // ---------- Stock -> Build ----------
            if (move instanceof StockMoves sm) {
                int b = sm.getBuildIndex(); // 0-based

                BuildPile buildPile = getBuildPile(b);

                Card top = p.getStockPile().peekTopCard();
                if (top == null) continue; // nothing to play

                if (!buildPile.canPlaceCard(top)) continue; // illegal move

                Card c = p.getStockPile().playCard();
                board.putCard(b, c);
                continue;
            }

            // ---------- Hand/Discard moves ----------
            if (move instanceof CardMoves cm) {
                char from = cm.getFromPile(); // Later: validate allowed values ('h','d') in move creation OR throw here
                char to = cm.getToPile();     // Later: validate allowed values ('b','d') in move creation OR throw here

                switch (from) {

                    // ----- From Hand -----
                    case 'h': {
                        if (to == 'd') {
                            // hand -> discard ends the turn

                            // Later: takeCard will throw if index out of range -> can wrap/convert to your own exception
                            Card c = p.getHand().takeCard(cm.getFromIndex());

                            // NOTE: getDiscardPile expects 1-based (1..4) in your Player code.
                            // Later: unify indices (prefer 0-based everywhere) OR convert indices here.
                            p.getDiscardPile(cm.getToIndex()).discard(c);

                            return; // end turn (rule)
                        }

                        if (to == 'b') {
                            // hand -> build

                            int buildIndex = cm.getToIndex(); // NOTE: must match Board indexing (0..3)
                            var buildPile = getBuildPile(buildIndex);

                            // check the card first (don’t remove it yet)
                            // Later: getCard/takeCard are 1-based in your Hand -> keep consistent with Moves
                            Card peek = p.getHand().getCard(cm.getFromIndex());

                            // peek should never be null if getCard validates; keep this if you want extra safety.
                            if (peek == null) break;

                            // Later: instead of break, throw your custom IllegalMoveException (cannot place on build)
                            if (!buildPile.canPlaceCard(peek)) break;

                            // now remove from hand and place on build pile
                            Card c = p.getHand().takeCard(cm.getFromIndex());
                            board.putCard(buildIndex, c);
                            break;
                        }

                        // Unknown target
                        // Later: replace with your custom exception (e.g., InvalidMoveException)
                        throw new IllegalArgumentException("Unknown 'to' pile from hand: " + to);
                    }

                    // ----- From Discard -----
                    case 'd': {
                        // NOTE: getDiscardPile expects 1-based (1..4)
                        // Later: unify indexing or convert here.
                        DiscardPile dp = p.getDiscardPile(cm.getFromIndex());
                        BuildPile buildPile = getBuildPile(cm.getToIndex());

                        // check the top discard card first (don’t remove it yet)
                        Card top = dp.peekTopCard();

                        // Later: if discard is empty but move requested -> throw your custom InvalidMoveException
                        if (top == null) break;

                        // Later: instead of break, throw your custom IllegalMoveException
                        if (!buildPile.canPlaceCard(top)) break;

                        // now take it and place it
                        Card c = dp.takeTop(); // After peek, should not be null; if null -> throw (state bug)
                        board.putCard(cm.getToIndex(), c);
                        break;
                    }
                    default:
                        // TODO: replace with your custom exception (e.g., InvalidMoveException)
                        throw new IllegalArgumentException("Unknown 'from' pile: " + from);
                }
            }
            // Else: if a move type is unknown -> throw your custom exception.
        }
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
        refillHand(currentPlayer);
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

    private void refillHand(Player player) {
        while (player.getHand().size() < 5) {
            Card drawn = board.draw();
            if (drawn == null) {
                break;
            }
            player.getHand().draw(drawn);
        }
    }
}

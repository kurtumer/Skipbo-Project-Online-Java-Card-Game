package Local.Model.Players;

import Local.Model.Game;
import Local.Model.Moves.Moves;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import Local.View.TuiView;

import java.util.ArrayList;
import java.util.List;

public abstract class Player {
    public final int SIZE = 4;
    private final String name;
    private final Hand hand;
    private List<DiscardPile> discardPiles = new ArrayList<>();
    private StockPile stockPile;


    /**
     * Constructs a new Player with a hand and stock pile.
     *
     * @param name      the player's name
     * @param hand      the player's hand
     * @param stockPile the player's stock pile
     */
    public Player(String name, Hand hand, StockPile stockPile) {
        this.name = name;
        this.hand = hand;
        this.stockPile = stockPile; // <-- missing
        for (int i = 0; i < SIZE; i++) discardPiles.add(new DiscardPile());
    }


    /**
     * Returns the player's name.
     *
     * @return the name
     */
    public String getName(){
        return name;
    }

    /**
     * Returns the player's hand.
     *
     * @return the hand
     */
    public Hand getHand(){
        return hand;
    }

    /**
     * Returns the player's discard pile at the given index (1-based).
     *
     * @param index the discard pile index (1..SIZE)
     * @return the requested discard pile
     *
     */
    public DiscardPile getIndexedDiscardPile(int index) {
        return discardPiles.get(index - 1);
    }


    /**
     * Determines the next move for this player.
     *
     * @param game the current game state
     * @return the next move to attempt
     */
    public abstract Moves determineMove(Game game);


    /**
     * Executes this player's move.
     *
     * @param game the current game state
     */
    public void makeMove(Game game){
        boolean turnOver = false;
        while (!turnOver){
            Moves move = determineMove(game);

            Game.MoveResult result = game.applyMove(move, this);
            if (!result.isApplied()) {
                if (result.isEndTurn()) {
                    game.refillHand(this);
                    turnOver = true;
                    if (this instanceof HumanPlayer) {
                        renderBoard(game);
                    }
                    break;
                }
                if (this instanceof HumanPlayer) {
                    String message = result.getMessage();
                    if (message != null && !message.isBlank()) {
                        System.out.println(message);
                    } else {
                        System.out.println("Illegal move. Try again.");
                    }
                    continue;
                }
                // If AI produces an illegal move, stop to avoid infinite loops.
                turnOver = true;
                break;
            }

            if (result.isEndTurn()) {
                game.refillHand(this);
                turnOver = true;
                if (this instanceof HumanPlayer) {
                    renderBoard(game);
                }
                break;
            }

            if (game.gameOver()) {
                turnOver = true;
                if (this instanceof HumanPlayer) {
                    renderBoard(game);
                }
                break;
            }

            if (getHand().isEmpty()) {
                game.refillHand(this);
            }

            if (this instanceof HumanPlayer) {
                renderBoard(game);
            }
        }
    }


    /**
     * Returns the discard pile at the given index (1-based).
     *
     * @param index the discard pile index (1..SIZE)
     * @return the requested discard pile
     *
     */
    public DiscardPile getDiscardPile(int index) {
        return discardPiles.get(index-1);
    }


    /**
     * Returns the player's stock pile.
     *
     * @return stockPile the stock pile
     */
    public StockPile getStockPile() {
        return stockPile;
    }


    /**
     * Clears this player's piles in preparation for a new round.
     *
     */
    public void resetForNewRound() {
        hand.clear();
        stockPile.clear();
        for (DiscardPile pile : discardPiles) {
            pile.clear();
        }
    }

    /**
     * Renders the game state for this player.
     *
     * @param game the current game state
     */
    protected void renderBoard(Game game) {
        TuiView.printBoard(System.out, game);
    }

}

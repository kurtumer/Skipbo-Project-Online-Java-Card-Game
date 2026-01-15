package Local.Model.Players;

import Local.Model.Game;
import Local.Model.Moves.Moves;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import java.util.ArrayList;
import java.util.List;

public abstract class Player {
    public final int SIZE = 4;
    private final String name;
    private final Hand hand;
    private List<DiscardPile> discardPiles = new ArrayList<>();
    private StockPile stockPile;

    public Player(String name, Hand hand, StockPile stockPile) {
        this.name = name;
        this.hand = hand;
        this.stockPile = stockPile; // <-- missing
        for (int i = 0; i < SIZE; i++) discardPiles.add(new DiscardPile());
    }


    public String getName(){
        return name;
    }

    public Hand getHand(){
        return hand;
    }

    public DiscardPile getIndexedDiscardPile(int index) {
        return discardPiles.get(index - 1);
    }
    public abstract Moves determineMove(Game game);
    /**
     * Executes a full turn for AI/simulated players. Network games apply moves via GameRoom.
     */
    public void makeMove(Game game){
        boolean turnOver = false;
        while (!turnOver){
            Moves move = determineMove(game);

            Game.MoveResult result = game.applyMove(move, this);
            if (!result.isApplied()) {
                if (result.isEndTurn()) {
                    game.refillHand(this);
                }
                turnOver = true;
                break;
            }

            if (result.isEndTurn()) {
                game.refillHand(this);
                turnOver = true;
                break;
            }

            if (game.gameOver()) {
                turnOver = true;
                break;
            }

            if (getHand().isEmpty()) {
                game.refillHand(this);
            }
        }
    }

    public DiscardPile getDiscardPile(int index) {
        return discardPiles.get(index-1);
    }

    public StockPile getStockPile() {
        return stockPile;
    }

    public void resetForNewRound() {
        hand.clear();
        stockPile.clear();
        for (DiscardPile pile : discardPiles) {
            pile.clear();
        }
    }

}

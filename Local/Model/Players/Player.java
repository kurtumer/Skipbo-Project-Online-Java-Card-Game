package Local.Model.Players;

import Local.Model.Game;
import Local.Model.Moves.Moves;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import Local.View.RemoteTuiView;
import Local.View.LocalTuiView;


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

    protected void renderBoard(Game game) {
        LocalTuiView.printBoard(System.out, game);
    }

}

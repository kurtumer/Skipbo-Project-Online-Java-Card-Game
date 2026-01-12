package Model.Players;

import Model.Board;
import Model.Game;
import Model.Moves.Moves;
import Model.piles.DiscardPile;
import Model.piles.Hand;
import Model.piles.StockPile;
import View.TuiView;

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
    //TODO: fix this

    // TODO: We will pass game instance
    public abstract Moves determineMove(Board board);
    public void makeMove(Game game){
        boolean turnOver = false;
        Board board = game.getBoard();
        List<Moves> turnMoves = new ArrayList<>();

        while (!turnOver){
            Moves move = determineMove(board);

            Game.MoveResult result = game.applyMove(move, this);
            if (!result.isApplied()) {
                if (result.isEndTurn()) {
                    game.refillHand(this);
                    turnOver = true;
                    if (this instanceof HumanPlayer) {
                        TuiView.printBoard(System.out, game);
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
                    TuiView.printBoard(System.out, game);
                }
                break;
            }

            if (game.gameOver()) {
                turnOver = true;
                if (this instanceof HumanPlayer) {
                    TuiView.printBoard(System.out, game);
                }
                break;
            }

            if (getHand().isEmpty()) {
                game.refillHand(this);
            }

            if (this instanceof HumanPlayer) {
                TuiView.printBoard(System.out, game);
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

    public void setStockPile(StockPile stockPile) {
        this.stockPile = stockPile;
    }


}

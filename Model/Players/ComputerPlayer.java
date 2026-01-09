package Model.Players;

import Model.Board;
import Model.Moves.Moves;
import Model.piles.Hand;
import Model.piles.StockPile;

public class ComputerPlayer extends Player{
    private final Strategy STRATEGY = null;
    public ComputerPlayer(String name, Hand hand, StockPile stockPile) {
        super(name, hand, stockPile);
        //this.strategy = strategy;
    }

    @Override
    public Moves determineMove(Board board) {
        return STRATEGY.determineMove(board, getHand());
    }
}

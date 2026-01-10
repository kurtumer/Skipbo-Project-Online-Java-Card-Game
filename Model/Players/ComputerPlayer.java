package Model.Players;

import Model.Board;
import Model.Moves.Moves;
import Model.piles.Hand;
import Model.piles.StockPile;

public class ComputerPlayer extends Player{
    private Strategy strategy;
    public ComputerPlayer(String name, Hand hand, StockPile stockPile, Strategy strategy) {
        super(name, hand, stockPile);
        this.strategy = strategy;
    }

    @Override
    public Moves determineMove(Board board) {
        return strategy.determineMove(board, getHand());
    }

    public Strategy getStrategy(){
        return strategy;
    }

    public void setStrategy(Strategy strategy) {
        this.strategy = strategy;
    }
}

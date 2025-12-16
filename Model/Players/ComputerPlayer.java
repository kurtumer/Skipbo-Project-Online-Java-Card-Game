package Model.Players;

import Model.Board;
import Model.piles.Hand;

public class ComputerPlayer extends Player{
    private final Strategy STRATEGY = null;
    public ComputerPlayer(String name, Hand hand) {
        super(name, hand);
        //this.strategy = strategy;
    }

    @Override
    public int determineMove(Board board) {
        return STRATEGY.determineMove(board, getHand());
    }
}

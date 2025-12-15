package Model.Players;

import Model.Board;
import Model.piles.Hand;

public class ComputerPlayer extends Player{
    public ComputerPlayer(String name, Hand hand) {
        super(name, hand);
    }

    @Override
    public int determineMove(Board board) {
        return 0;
    }
}

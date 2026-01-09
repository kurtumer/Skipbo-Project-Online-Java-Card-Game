package Model.Players;

import Model.Board;
import Model.Moves.Moves;
import Model.piles.Hand;


public class NaiveStrategy implements Strategy{

    private static final String NAME = "Naive";
    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public Moves determineMove(Board board, Hand hand) {
        return null;
    }
}

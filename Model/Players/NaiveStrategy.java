package Model.Players;

import Model.Board;
import Model.piles.Hand;


public class NaiveStrategy implements Strategy{

    private static final String NAME = "Naive";
    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public int determineMove(Board board, Hand hand) {
        return 0;
    }
}

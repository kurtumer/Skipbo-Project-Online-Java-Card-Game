package Model.Players;

import Model.Board;
import Model.piles.Hand;

public interface Strategy {

    String getName();
    int determineMove(Board board, Hand hand);
}

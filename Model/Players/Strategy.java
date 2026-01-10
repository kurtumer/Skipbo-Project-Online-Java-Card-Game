package Model.Players;

import Model.Board;
import Model.Moves.Moves;
import Model.piles.Hand;

public interface Strategy {

    String getName();
    Moves determineMove(Board board, Player player);
}

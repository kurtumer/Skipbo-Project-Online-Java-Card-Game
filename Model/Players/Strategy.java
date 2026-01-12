package Model.Players;

import Model.Game;
import Model.Moves.Moves;

public interface Strategy {

    String getName();
    Moves determineMove(Game game, Player player);
}

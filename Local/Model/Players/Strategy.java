package Local.Model.Players;

import Local.Model.Game;
import Local.Model.Moves.Moves;

public interface Strategy {

    String getName();
    Moves determineMove(Game game, Player player);
}

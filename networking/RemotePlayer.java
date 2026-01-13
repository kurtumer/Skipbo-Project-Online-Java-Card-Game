package networking;

import Local.Model.Game;
import Local.Model.Moves.Moves;
import Local.Model.Players.Player;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;

public class RemotePlayer extends Player {
    public RemotePlayer(String name) {
        super(name, new Hand(), new StockPile());
    }

    @Override
    public Moves determineMove(Game game) {
        return null;
    }
}

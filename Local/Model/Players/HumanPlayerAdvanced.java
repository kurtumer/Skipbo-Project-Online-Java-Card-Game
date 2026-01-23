package Local.Model.Players;

import Local.Model.Game;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import Local.View.LocalTuiView;
import Local.View.TuiViewAdvanced2;

public class HumanPlayerAdvanced extends HumanPlayer {
    public HumanPlayerAdvanced(String name, Hand hand, StockPile stockPile) {
        super(name, hand, stockPile);
    }

    @Override
    protected void renderBoard(Game game) {
        LocalTuiView.printBoard(System.out, game);
    }
}

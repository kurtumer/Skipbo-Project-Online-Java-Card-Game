package Local.Model.Players;

import Local.Model.Game;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import Local.View.TuiViewAdvanced2;

/**
 * Human player that renders the advanced TUI view.
 */
public class HumanPlayerAdvanced extends HumanPlayer {

    /**
     * Constructs a new HumanPlayerAdvanced.
     *
     * @param name      the player's name
     * @param hand      the player's hand
     * @param stockPile the player's stock pile
     */
    public HumanPlayerAdvanced(String name, Hand hand, StockPile stockPile) {
        super(name, hand, stockPile);
    }

    /**
     * Renders the current game state using the advanced TUI.
     *
     * @param game the current game state
     */
    @Override
    protected void renderBoard(Game game) {
        TuiViewAdvanced2.printBoard(System.out, game);
    }
}

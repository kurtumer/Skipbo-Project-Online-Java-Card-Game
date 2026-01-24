package local.model.players;

import local.model.Game;
import local.model.piles.Hand;
import local.model.piles.StockPile;
import local.view.LocalTuiView;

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
        LocalTuiView.printBoard(System.out, game);
    }
}

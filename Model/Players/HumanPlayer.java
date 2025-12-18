package Model.Players;

import Model.Board;
import Model.piles.Hand;
import Model.piles.StockPile;

public class HumanPlayer extends Player{

    public HumanPlayer(String name, Hand hand, StockPile stockPile) {
        super(name, hand, stockPile);
    }

    @Override
    public int determineMove(Board board) {
        return 0;
    }
}

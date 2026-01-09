package Model.Players;

import Model.Board;
import Model.Moves.Moves;
import Model.piles.Hand;
import Model.piles.StockPile;

public class HumanPlayer extends Player{

    private String name;

    public HumanPlayer(String name, Hand hand, StockPile stockPile) {
        super(name, hand, stockPile);
    }

    @Override
    public Moves determineMove(Board board) {
        return null;
    }
    /// * @return true for HumanPlayer


    public boolean isHuman(){
        return true;
    }

    /// @return the player's name
    @Override
    public String getName(){
        this.name = name;
        return name;
    }

    /*public Move getMove(){

    }
*/
}

package Local.Model.Players;

import Local.Model.Game;
import Local.Model.Moves.Moves;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;

public class ComputerPlayer extends Player{
    private Strategy strategy;
    public ComputerPlayer(String name, Hand hand, StockPile stockPile, Strategy strategy) {
        super(name, hand, stockPile);
        this.strategy = strategy;
    }

    @Override
    public Moves determineMove(Game game) {
        return strategy.determineMove(game, this);
    }

    public Strategy getStrategy(){
        return strategy;
    }

    public void setStrategy(Strategy strategy) {
        this.strategy = strategy;
    }
}

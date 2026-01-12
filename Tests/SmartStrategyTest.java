package Tests;

import Model.Board;
import Model.Card;
import Model.Game;
import Model.Moves.Moves;
import Model.Moves.StockMoves;
import Model.Players.Player;
import Model.Players.SmartStrategy;
import Model.piles.Hand;
import Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SmartStrategyTest {

    private static class TestPlayer extends Player {
        TestPlayer(String name) {
            super(name, new Hand(), new StockPile());
        }

        @Override
        public Moves determineMove(Game game) {
            return null;
        }
    }

    @Test
    void choosesBuildPileThatBlocksOpponentStock() {
        TestPlayer me = new TestPlayer("Me");
        TestPlayer opponent = new TestPlayer("Opp");
        Game game = new Game(List.of(me, opponent));

        game.startNewRound(me);
        TestSupport.clearPlayer(me);
        TestSupport.clearPlayer(opponent);

        Board board = game.getBoard();
        TestSupport.buildToExpected(board, 0, 5);

        me.getStockPile().draw(new Card(0, Card.CardColor.WILD));
        opponent.getStockPile().draw(new Card(5, Card.CardColor.RED));

        SmartStrategy strategy = new SmartStrategy();
        Moves move = strategy.determineMove(game, me);

        StockMoves sm = assertInstanceOf(StockMoves.class, move);
        assertEquals(0, sm.getBuildIndex());
    }

}

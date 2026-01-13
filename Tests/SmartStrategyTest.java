package Tests;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.Game;
import Local.Model.Moves.Moves;
import Local.Model.Moves.StockMoves;
import Local.Model.Players.Player;
import Local.Model.Players.SmartStrategy;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SmartStrategyTest {
    private TestPlayer me;
    private TestPlayer opponent;
    private Game game;

    private static class TestPlayer extends Player {
        TestPlayer(String name) {
            super(name, new Hand(), new StockPile());
        }

        @Override
        public Moves determineMove(Game game) {
            return null;
        }
    }

    @BeforeEach
    void setUp() {
        me = new TestPlayer("Me");
        opponent = new TestPlayer("Opp");
        game = new Game(List.of(me, opponent));
        game.startNewRound(me);
        TestSupport.clearPlayer(me);
        TestSupport.clearPlayer(opponent);
    }

    @Test
    void choosesBuildPileThatBlocksOpponentStock() {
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

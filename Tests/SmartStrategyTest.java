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
        clearPlayer(me);
        clearPlayer(opponent);

        Board board = game.getBoard();
        buildToExpected(board, 0, 5);

        me.getStockPile().draw(new Card(0, Card.CardColor.WILD));
        opponent.getStockPile().draw(new Card(5, Card.CardColor.RED));

        SmartStrategy strategy = new SmartStrategy();
        Moves move = strategy.determineMove(game, me);

        assertTrue(move instanceof StockMoves);
        StockMoves sm = (StockMoves) move;
        assertEquals(0, sm.getBuildIndex());
    }

    private void buildToExpected(Board board, int pileIndex, int expectedValue) {
        if (expectedValue < 1 || expectedValue > 12) {
            throw new IllegalArgumentException("expectedValue must be in 1..12");
        }
        for (int i = 1; i < expectedValue; i++) {
            board.putCard(pileIndex, new Card(i, Card.CardColor.BLUE));
        }
    }

    private void clearPlayer(Player player) {
        player.getHand().clear();
        player.getStockPile().clear();
        for (int i = 1; i <= player.SIZE; i++) {
            player.getDiscardPile(i).clear();
        }
    }
}

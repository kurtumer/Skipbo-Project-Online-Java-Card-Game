package Tests;

import Model.Board;
import Model.Card;
import Model.Game;
import Model.Moves.Moves;
import Model.Players.Player;
import Model.piles.Hand;
import Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GameScoringTest {

    private static class TestPlayer extends Player {
        TestPlayer(String name) {
            super(name, new Hand(), new StockPile());
        }

        @Override
        public Moves determineMove(Board board) {
            return null;
        }
    }

    @Test
    void finishRoundAwardsPointsBasedOnOpponentStockCards() {
        Player p1 = new TestPlayer("P1");
        Player p2 = new TestPlayer("P2");
        Game game = new Game(List.of(p1, p2));

        game.startNewRound(p1);
        setStockSize(p1.getStockPile(), 0);
        setStockSize(p2.getStockPile(), 4);

        assertTrue(game.gameOver());

        Game.RoundResult result = game.finishRound();

        assertEquals(25 + 4 * 5, result.getPointsAwarded());
        assertEquals(result.getPointsAwarded(), game.getScore(p1));
        assertEquals(0, game.getScore(p2));

        Game.RoundResult resultAgain = game.finishRound();
        assertEquals(result.getTotalScore(), resultAgain.getTotalScore());
        assertEquals(result.getPointsAwarded(), resultAgain.getPointsAwarded());
    }

    private void setStockSize(StockPile pile, int count) {
        pile.clear();
        for (int i = 0; i < count; i++) {
            pile.draw(new Card(1, Card.CardColor.BLUE));
        }
    }
}

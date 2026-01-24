package tests;

import local.model.Game;
import local.model.moves.Moves;
import local.model.players.Player;
import local.model.piles.Hand;
import local.model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GameScoringTest {
    private Player p1;
    private Player p2;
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
        p1 = new TestPlayer("P1");
        p2 = new TestPlayer("P2");
        game = new Game(List.of(p1, p2));
    }

    @Test
    void finishRoundAwardsPointsBasedOnOpponentStockCards() {
        game.startNewRound(p1);
        TestSupport.setStockSize(p1.getStockPile(), 0);
        TestSupport.setStockSize(p2.getStockPile(), 4);

        assertTrue(game.gameOver());

        Game.RoundResult result = game.finishRound();

        assertEquals(25 + 4 * 5, result.getPointsAwarded());
        assertEquals(result.getPointsAwarded(), game.getScore(p1));
        assertEquals(0, game.getScore(p2));

        Game.RoundResult resultAgain = game.finishRound();
        assertEquals(result.getTotalScore(), resultAgain.getTotalScore());
        assertEquals(result.getPointsAwarded(), resultAgain.getPointsAwarded());
    }

    @Test
    void resolveStalemateAwardsPointsToSmallestStockPile() {
        game.startNewRound(p1);
        TestSupport.setStockSize(p1.getStockPile(), 2);
        TestSupport.setStockSize(p2.getStockPile(), 5);

        Game.RoundResult result = game.resolveStalemate();

        assertSame(p1, result.getWinner());
        assertEquals(25 + 5 * 5, result.getPointsAwarded());
        assertEquals(result.getPointsAwarded(), game.getScore(p1));
    }

}

package Tests;

import Local.Model.Game;
import Local.Model.Moves.Moves;
import Local.Model.Players.Player;
import Local.Model.exceptions.RoundNotOverException;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GameRoundFlowTest {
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
    void finishRoundThrowsWhenRoundIsNotOver() {
        assertFalse(game.gameOver());
        assertThrows(RoundNotOverException.class, game::finishRound);
    }

    @Test
    void playRoundReturnsWinnerAndScores() {
        game.startNewRound(p1);
        TestSupport.setStockSize(p1.getStockPile(), 0);
        TestSupport.setStockSize(p2.getStockPile(), 3);

        Game.RoundResult result = game.playRound();

        assertSame(p1, result.getWinner());
        assertEquals(25 + 3 * 5, result.getPointsAwarded());
        assertEquals(result.getPointsAwarded(), game.getScore(p1));
    }

    @Test
    void playMatchStopsWhenWinnerReachesWinningScore() {
        game.startNewRound(p1);
        TestSupport.setStockSize(p1.getStockPile(), 0);
        TestSupport.setStockSize(p2.getStockPile(), 95); // 25 + 95*5 = 500

        Player winner = game.playMatch();

        assertSame(p1, winner);
        assertTrue(game.isMatchOver());
        assertSame(p1, game.getMatchWinner());
    }

}

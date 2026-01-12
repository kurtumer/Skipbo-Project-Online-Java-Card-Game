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

public class GameRoundFlowTest {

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
    void finishRoundThrowsWhenRoundIsNotOver() {
        Player p1 = new TestPlayer("P1");
        Player p2 = new TestPlayer("P2");
        Game game = new Game(List.of(p1, p2));

        assertFalse(game.gameOver());
        assertThrows(IllegalStateException.class, game::finishRound);
    }

    @Test
    void playRoundReturnsWinnerAndScores() {
        Player p1 = new TestPlayer("P1");
        Player p2 = new TestPlayer("P2");
        Game game = new Game(List.of(p1, p2));

        game.startNewRound(p1);
        setStockSize(p1.getStockPile(), 0);
        setStockSize(p2.getStockPile(), 3);

        Game.RoundResult result = game.playRound();

        assertSame(p1, result.getWinner());
        assertEquals(25 + 3 * 5, result.getPointsAwarded());
        assertEquals(result.getPointsAwarded(), game.getScore(p1));
    }

    @Test
    void playMatchStopsWhenWinnerReachesWinningScore() {
        Player p1 = new TestPlayer("P1");
        Player p2 = new TestPlayer("P2");
        Game game = new Game(List.of(p1, p2));

        game.startNewRound(p1);
        setStockSize(p1.getStockPile(), 0);
        setStockSize(p2.getStockPile(), 95); // 25 + 95*5 = 500

        Player winner = game.playMatch();

        assertSame(p1, winner);
        assertTrue(game.isMatchOver());
        assertSame(p1, game.getMatchWinner());
    }

    private void setStockSize(StockPile pile, int count) {
        pile.clear();
        for (int i = 0; i < count; i++) {
            pile.draw(new Card(1, Card.CardColor.RED));
        }
    }
}

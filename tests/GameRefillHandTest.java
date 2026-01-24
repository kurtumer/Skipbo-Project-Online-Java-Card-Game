package tests;

import local.model.Board;
import local.model.Card;
import local.model.Game;
import local.model.moves.Moves;
import local.model.players.Player;
import local.model.piles.Hand;
import local.model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GameRefillHandTest {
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
        game.startNewRound(p1);
        TestSupport.clearPlayer(p1);
        TestSupport.clearPlayer(p2);
    }

    @Test
    void refillHandDrawsFromCompletedPileWhenDrawPileEmpty() {
        Board board = game.getBoard();
        board.clearDrawPile();

        TestSupport.buildToExpected(board, 0, 12);
        assertTrue(board.putCard(0, new Card(12, Card.CardColor.BLUE)));

        assertEquals(12, board.getCompletedPileSize());

        game.refillHand(p1);

        assertEquals(5, p1.getHand().size());
        assertEquals(0, board.getCompletedPileSize());
        assertEquals(7, board.getDrawPile().size());
    }

    @Test
    void refillHandDoesNothingWhenNoCardsAvailable() {
        Board board = game.getBoard();
        board.clearDrawPile();

        long versionBefore = game.getProgressVersion();
        game.refillHand(p1);

        assertEquals(0, p1.getHand().size());
        assertEquals(versionBefore, game.getProgressVersion());
    }
}

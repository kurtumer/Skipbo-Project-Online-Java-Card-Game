package Tests;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.piles.DrawPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BoardCompletedPileTest {
    private Board board;

    @BeforeEach
    void setUp() {
        board = new Board(new DrawPile());
        board.getDrawPile().clear();
    }

    @Test
    void drawRefillsFromCompletedPileWhenDrawPileIsEmpty() {
        for (int i = 1; i <= 12; i++) {
            assertTrue(board.putCard(0, new Card(i, Card.CardColor.BLUE)));
        }

        assertEquals(12, board.getCompletedPileSize());
        assertEquals(0, board.getBuildPile(0).size());

        Card drawn = board.draw();

        assertNotNull(drawn);
        assertEquals(0, board.getCompletedPileSize());
        assertEquals(11, board.getDrawPile().size());
    }
}

package Tests;

import Model.Board;
import Model.Card;
import Model.piles.DrawPile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BoardCompletedPileTest {

    @Test
    void drawRefillsFromCompletedPileWhenDrawPileIsEmpty() {
        Board board = new Board(new DrawPile());
        board.getDrawPile().clear();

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

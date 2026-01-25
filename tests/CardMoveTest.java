package tests;

import local.model.moves.CardMove;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class CardMoveTest {
    private char fromPile;
    private int fromIndex;
    private char toPile;
    private int toIndex;
    private CardMove move;

    @BeforeEach
    void setUp() {
        fromPile = 'h';
        fromIndex = 2;
        toPile = 'b';
        toIndex = 1;
        move = new CardMove(fromPile, fromIndex, toPile, toIndex);
    }

    @Test
    void constructorAndGettersShouldReturnCorrectValues() {
        assertEquals(fromPile, move.getFromPile());
        assertEquals(fromIndex, move.getFromIndex());
        assertEquals(toPile, move.getToPile());
        assertEquals(toIndex, move.getToIndex());
    }

    @Test
    void endTurnShouldReturnTrueWhenHandToDiscard() {
        CardMove move = new CardMove('h', 0, 'd', 0);

        assertTrue(move.endTurn());
    }

    @Test
    void endTurnShouldReturnFalseWhenHandToBuild() {
        CardMove move = new CardMove('h', 1, 'b', 0);

        assertFalse(move.endTurn());
    }

    @Test
    void endTurnShouldReturnFalseWhenStockToBuild() {
        CardMove move = new CardMove('s', 0, 'b', 2);

        assertFalse(move.endTurn());
    }

    @Test
    void endTurnShouldReturnFalseWhenDiscardToBuild() {
        CardMove move = new CardMove('d', 3, 'b', 1);

        assertFalse(move.endTurn());
    }
}

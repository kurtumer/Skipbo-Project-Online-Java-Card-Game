package Tests;

import Model.Moves.CardMoves;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class CardMovesTest {
    @Test
    void constructorAndGettersShouldReturnCorrectValues() {
        char fromPile = 'h';
        int fromIndex = 2;
        char toPile = 'b';
        int toIndex = 1;


        CardMoves move = new CardMoves(fromPile, fromIndex, toPile, toIndex);

        assertEquals(fromPile, move.getFromPile());
        assertEquals(fromIndex, move.getFromIndex());
        assertEquals(toPile, move.getToPile());
        assertEquals(toIndex, move.getToIndex());
    }

    @Test
    void endTurnShouldReturnTrueWhenHandToDiscard() {
        CardMoves move = new CardMoves('h', 0, 'd', 0);

        assertTrue(move.endTurn());
    }

    @Test
    void endTurnShouldReturnFalseWhenHandToBuild() {
        CardMoves move = new CardMoves('h', 1, 'b', 0);

        assertFalse(move.endTurn());
    }

    @Test
    void endTurnShouldReturnFalseWhenStockToBuild() {
        CardMoves move = new CardMoves('s', 0, 'b', 2);

        assertFalse(move.endTurn());
    }

    @Test
    void endTurnShouldReturnFalseWhenDiscardToBuild() {
        CardMoves move = new CardMoves('d', 3, 'b', 1);

        assertFalse(move.endTurn());
    }
}

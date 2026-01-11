package Tests;

import Model.Moves.StockMoves;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class StockMovesTest {
    @Test
    void constructorAndGettersShouldReturnCorrectValues() {

        char action = 'b';
        int buildIndex = 2;

        StockMoves move = new StockMoves(action, buildIndex);

        assertEquals(action, move.getAction());
        assertEquals(buildIndex, move.getBuildIndex());
    }

    @Test
    void endTurnShouldAlwaysReturnFalse() {
        StockMoves move1 = new StockMoves('b', 0);
        StockMoves move2 = new StockMoves('b', 3);

        assertFalse(move1.endTurn());
        assertFalse(move2.endTurn());
    }
}

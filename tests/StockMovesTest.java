package tests;

import local.model.moves.StockMoves;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class StockMovesTest {
    private char action;
    private int buildIndex;
    private StockMoves move;

    @BeforeEach
    void setUp() {
        action = 'b';
        buildIndex = 2;
        move = new StockMoves(action, buildIndex);
    }

    @Test
    void constructorAndGettersShouldReturnCorrectValues() {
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

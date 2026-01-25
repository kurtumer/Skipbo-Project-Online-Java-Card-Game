package tests;

import local.model.moves.StockMove;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class StockMoveTest {
    private char action;
    private int buildIndex;
    private StockMove move;

    @BeforeEach
    void setUp() {
        action = 'b';
        buildIndex = 2;
        move = new StockMove(action, buildIndex);
    }

    @Test
    void constructorAndGettersShouldReturnCorrectValues() {
        assertEquals(action, move.getAction());
        assertEquals(buildIndex, move.getBuildIndex());
    }

    @Test
    void endTurnShouldAlwaysReturnFalse() {
        StockMove move1 = new StockMove('b', 0);
        StockMove move2 = new StockMove('b', 3);

        assertFalse(move1.endTurn());
        assertFalse(move2.endTurn());
    }
}

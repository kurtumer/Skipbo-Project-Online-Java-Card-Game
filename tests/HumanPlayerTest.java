package tests;

import local.model.players.HumanPlayer;
import local.model.piles.Hand;
import local.model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link HumanPlayer} identity and human flag behavior.
 *
 * @ensures Only test-local player instances are created.
 */
public class HumanPlayerTest {
    private Hand hand;
    private StockPile stockPile;
    private HumanPlayer player;

    /**
     * Initializes a human player with empty piles.
     *
     * @ensures {@code player} is created with empty hand and stock pile.
     */
    @BeforeEach
    void setUp() {
        hand = new Hand();
        stockPile = new StockPile();
        player = new HumanPlayer("Alice", hand, stockPile);
    }

    /**
     * Confirms human players report {@code true} for {@link HumanPlayer#isHuman()}.
     *
     * @requires {@code player} is initialized.
     * @ensures {@code isHuman()} returns {@code true}.
     */
    @Test
    void isHumanReturnsTrue() {
        assertTrue(player.isHuman());
    }

    /**
     * Ensures getName returns the name supplied at construction.
     *
     * @requires {@code player} is initialized.
     * @ensures Returned name matches the constructor argument.
     */
    @Test
    void getNameReturnsConstructorName() {
        assertEquals("Alice", player.getName());
    }

}

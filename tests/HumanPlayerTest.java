package tests;

import local.model.players.HumanPlayer;
import local.model.piles.Hand;
import local.model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class HumanPlayerTest {
    private Hand hand;
    private StockPile stockPile;
    private HumanPlayer player;

    @BeforeEach
    void setUp() {
        hand = new Hand();
        stockPile = new StockPile();
        player = new HumanPlayer("Alice", hand, stockPile);
    }

    @Test
    void isHumanShouldReturnTrue() {
        assertTrue(player.isHuman());
    }

    @Test
    void getNameShouldReturnConstructorName() {
        assertEquals("Alice", player.getName());
    }

}

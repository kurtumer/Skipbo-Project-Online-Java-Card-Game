package Tests;

import Model.Players.HumanPlayer;
import Model.piles.Hand;
import Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class HumanPlayerTest {

    @Test
    void isHumanShouldReturnTrue() {
        Hand hand = new Hand();
        StockPile stockPile = new StockPile();

        HumanPlayer player = new HumanPlayer("Alice", hand, stockPile);

        assertTrue(player.isHuman());
    }

    @Test
    void getNameShouldReturnConstructorName() {
        Hand hand = new Hand();
        StockPile stockPile = new StockPile();

        HumanPlayer player = new HumanPlayer("Alice", hand, stockPile);

        assertEquals("Alice", player.getName());
    }

}

package tests;

import local.model.Card;
import local.model.Card.CardColor;
import local.model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StockPileTest {
    private StockPile stockPile;

    @BeforeEach
    void setUp() {
        stockPile = new StockPile();
    }

    @Test
    void testPlayCardWhenStockPileIsNotEmpty() {
        Card card1 = new Card(5, CardColor.BLUE);
        Card card2 = new Card(7, CardColor.RED);
        stockPile.draw(card1);
        stockPile.draw(card2);

        Card playedCard = stockPile.playCard();

        assertNotNull(playedCard, "Played card should not be null");
        assertEquals(card2, playedCard, "Played card should be the last card added to the stock pile");
        assertEquals(1, stockPile.getPile().size(), "Stock pile size should decrease by 1 after playing a card");
        assertFalse(stockPile.isCompleted(), "Stock pile should not be empty after playing a card");
    }

    @Test
    void testPlayCardWhenStockPileIsEmpty() {
        Card playedCard = stockPile.playCard();

        assertNull(playedCard, "Played card should be null when stock pile is empty");
        assertTrue(stockPile.isCompleted(), "Stock pile should remain empty when no cards are present");
    }
}

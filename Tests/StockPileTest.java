package Tests;

import Model.Card;
import Model.Card.CardColor;
import Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StockPileTest {

    @Test
    void testPlayCardWhenStockPileIsNotEmpty() {
        // Arrange
        StockPile stockPile = new StockPile();
        Card card1 = new Card(5, CardColor.BLUE);
        Card card2 = new Card(7, CardColor.RED);
        stockPile.draw(card1);
        stockPile.draw(card2);

        // Act
        Card playedCard = stockPile.playCard();

        // Assert
        assertNotNull(playedCard, "Played card should not be null");
        assertEquals(card2, playedCard, "Played card should be the last card added to the stock pile");
        assertEquals(1, stockPile.getPile().size(), "Stock pile size should decrease by 1 after playing a card");
        assertFalse(stockPile.isCompleted(), "Stock pile should not be empty after playing a card");
    }

    @Test
    void testPlayCardWhenStockPileIsEmpty() {
        // Arrange
        StockPile stockPile = new StockPile();

        // Act
        Card playedCard = stockPile.playCard();

        // Assert
        assertNull(playedCard, "Played card should be null when stock pile is empty");
        assertTrue(stockPile.isCompleted(), "Stock pile should remain empty when no cards are present");
    }
}
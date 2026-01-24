package tests;

import local.model.Card;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class CardTest {
    private Card card;

    @BeforeEach
    void setUp() {
        card = new Card(1, Card.CardColor.BLUE);
    }

    @Test
    void constructorShouldSetNumberAndColor() {
        Card card = new Card(5, Card.CardColor.RED);

        assertEquals(5, card.getCardNumber());
        assertEquals(Card.CardColor.RED, card.getCardColor());
    }

    @Test
    void settersShouldUpdateCardNumberAndColor() {
        card.setCardNumber(12);
        card.setCardColor(Card.CardColor.GREEN);

        assertEquals(12, card.getCardNumber());
        assertEquals(Card.CardColor.GREEN, card.getCardColor());
    }

    @Test
    void isWildShouldReturnTrueForWildCard() {
        Card wildCard = new Card(0, Card.CardColor.WILD);

        assertTrue(wildCard.isWild());
    }

    @Test
    void isWildShouldReturnFalseForNonWildCards() {
        Card redCard = new Card(3, Card.CardColor.RED);
        Card blueCard = new Card(7, Card.CardColor.BLUE);
        Card greenCard = new Card(9, Card.CardColor.GREEN);
        Card yellowCard = new Card(11, Card.CardColor.YELLOW);

        assertFalse(redCard.isWild());
        assertFalse(blueCard.isWild());
        assertFalse(greenCard.isWild());
        assertFalse(yellowCard.isWild());
    }

    @Test
    void wildCardCanHaveAnyNumberButIsWildDependsOnlyOnColor() {
        Card wildWithZero = new Card(0, Card.CardColor.WILD);
        Card wildWithNumber = new Card(10, Card.CardColor.WILD);

        assertTrue(wildWithZero.isWild());
        assertTrue(wildWithNumber.isWild());
    }
}

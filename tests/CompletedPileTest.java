package tests;

import local.model.Card;
import local.model.piles.CompletedPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class CompletedPileTest {
    private CompletedPile pile;

    @BeforeEach
    void setUp() {
        pile = new CompletedPile();
    }

    private Card card(int number) {
        return new Card(number, Card.CardColor.GREEN);
    }

    @Test
    void drawAddsCardOnTop() {
        pile.draw(card(1));
        pile.draw(card(2));

        assertEquals(2, pile.size());
        assertEquals(2, pile.peekTopCard().getCardNumber());
    }

    @Test
    void drawRejectsNullCard() {
        NullPointerException ex = assertThrows(NullPointerException.class, () -> pile.draw(null));
        assertTrue(ex.getMessage().contains("card"));
    }

    @Test
    void deepCopyCreatesIndependentPileWithSameCardReferences() {
        Card c1 = card(3);
        Card c2 = card(4);
        pile.draw(c1);
        pile.draw(c2);

        CompletedPile copy = pile.deepCopy();

        assertEquals(pile.size(), copy.size());
        assertNotSame(pile.getPile(), copy.getPile());
        assertSame(c1, copy.getPile().get(0));
        assertSame(c2, copy.getPile().get(1));

        pile.draw(card(5));
        assertEquals(3, pile.size());
        assertEquals(2, copy.size());
    }
}

package Tests;

import Local.Model.Card;
import Local.Model.piles.DiscardPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class DiscardPileTest {
    private DiscardPile pile;

    @BeforeEach
    void setUp() {
        pile = new DiscardPile();
    }

    private Card card(int number) {
        return new Card(number, Card.CardColor.RED);
    }

    @Test
    void newPileShouldStartEmpty() {
        assertEquals(0, pile.size());
    }

    @Test
    void discardShouldAddCardToTopAndIncreaseSize() {
        pile.discard(card(5));

        assertEquals(1, pile.size());
    }

    @Test
    void discardShouldThrowNullPointerExceptionWhenCardIsNull() {
        NullPointerException ex = assertThrows(NullPointerException.class, () -> pile.discard(null));
        assertTrue(ex.getMessage().contains("card"));
    }

    @Test
    void takeTopShouldReturnLastDiscardedCard_LIFO() {
        Card c1 = card(1);
        Card c2 = card(2);
        Card c3 = card(3);

        pile.discard(c1);
        pile.discard(c2);
        pile.discard(c3);

        assertEquals(3, pile.size());

        assertSame(c3, pile.takeTop());
        assertEquals(2, pile.size());

        assertSame(c2, pile.takeTop());
        assertEquals(1, pile.size());

        assertSame(c1, pile.takeTop());
        assertEquals(0, pile.size());
    }

    @Test
    void takeTopOnEmptyShouldEitherReturnNullOrThrow() {
        try {
            Card result = pile.takeTop();
            assertNull(result, "If empty piles return a card, it should be null.");
        } catch (RuntimeException e) {

            assertTrue(true);
        }
    }

    @Test
    void deepCopyConstructorShouldCreateIndependentCopy() {
        DiscardPile original = new DiscardPile();
        original.discard(card(7));
        original.discard(card(8));

        DiscardPile copy = new DiscardPile(original);

        assertEquals(original.size(), copy.size());

        original.takeTop();

        assertNotEquals(original.size(), copy.size(),
                "Copy should be independent: changing original must not change copy.");
    }
}

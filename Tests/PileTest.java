package Tests;

import Model.Card;
import Model.piles.Pile;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class PileTest {

    private static class TestPile extends Pile {
        public TestPile() { super(); }
        public TestPile(Pile other) { super(other); }

        @Override
        public void draw(Card card) {
            addCardOnTop(card);
        }

        public Card publicDrawTopCard() { return drawTopCard(); }
        public void publicShuffle() { shuffle(); }
    }

    private Card card(int number) {
        return new Card(number, Card.CardColor.RED);
    }

    @Test
    void newPileShouldStartEmpty() {
        TestPile pile = new TestPile();

        assertEquals(0, pile.size());
        assertTrue(pile.isEmpty());
        assertNotNull(pile.getPile());
        assertTrue(pile.getPile().isEmpty());
    }

    @Test
    void addCardOnTopAndPeekTopCardShouldWork() {
        TestPile pile = new TestPile();
        Card c1 = card(1);
        Card c2 = card(2);

        pile.addCardOnTop(c1);
        assertSame(c1, pile.peekTopCard());

        pile.addCardOnTop(c2);
        assertSame(c2, pile.peekTopCard());
        assertEquals(2, pile.size());
    }

    @Test
    void peekTopCardShouldReturnNullWhenEmpty() {
        TestPile pile = new TestPile();
        assertNull(pile.peekTopCard());
    }

    @Test
    void drawTopCardShouldReturnNullWhenEmpty() {
        TestPile pile = new TestPile();
        assertNull(pile.publicDrawTopCard());
    }

    @Test
    void drawTopCardShouldRemoveAndReturnTopCard_LIFO() {
        TestPile pile = new TestPile();
        Card c1 = card(10);
        Card c2 = card(11);

        pile.addCardOnTop(c1);
        pile.addCardOnTop(c2);

        assertSame(c2, pile.publicDrawTopCard());
        assertEquals(1, pile.size());

        assertSame(c1, pile.publicDrawTopCard());
        assertEquals(0, pile.size());
    }

    @Test
    void drawCardsToListShouldDrawUpToCount() {
        TestPile pile = new TestPile();
        pile.addCardOnTop(card(1));
        pile.addCardOnTop(card(2));
        pile.addCardOnTop(card(3));

        List<Card> target = new ArrayList<>();
        pile.drawCardsToList(target, 2);

        assertEquals(2, target.size());
        assertEquals(1, pile.size());
    }

    @Test
    void drawCardsToListShouldDrawAllIfCountIsTooLarge() {
        TestPile pile = new TestPile();
        pile.addCardOnTop(card(1));
        pile.addCardOnTop(card(2));

        List<Card> target = new ArrayList<>();
        pile.drawCardsToList(target, 10);

        assertEquals(2, target.size());
        assertTrue(pile.isEmpty());
    }

    @Test
    void drawCardsToListShouldAllowZeroCount() {
        TestPile pile = new TestPile();
        pile.addCardOnTop(card(1));

        List<Card> target = new ArrayList<>();
        pile.drawCardsToList(target, 0);

        assertTrue(target.isEmpty());
        assertEquals(1, pile.size());
    }

    @Test
    void drawCardsToListShouldThrowForNullTarget() {
        TestPile pile = new TestPile();
        assertThrows(NullPointerException.class,
                () -> pile.drawCardsToList(null, 1));
    }

    @Test
    void drawCardsToListShouldThrowForNegativeCount() {
        TestPile pile = new TestPile();
        List<Card> target = new ArrayList<>();

        assertThrows(IllegalArgumentException.class,
                () -> pile.drawCardsToList(target, -1));
    }

    @Test
    void cardDrawToHandShouldDrawFiveCards() {
        TestPile pile = new TestPile();
        for (int i = 1; i <= 7; i++) {
            pile.addCardOnTop(card(i));
        }

        ArrayList<Card> hand = new ArrayList<>();
        pile.cardDrawToHand(hand);

        assertEquals(5, hand.size());
        assertEquals(2, pile.size());
    }

    @Test
    void clearShouldRemoveAllCards() {
        TestPile pile = new TestPile();
        pile.addCardOnTop(card(1));
        pile.addCardOnTop(card(2));

        pile.clear();

        assertTrue(pile.isEmpty());
        assertEquals(0, pile.size());
        assertNull(pile.peekTopCard());
    }

    @Test
    void copyConstructorShouldCreateIndependentPile() {
        TestPile original = new TestPile();
        original.addCardOnTop(card(1));
        original.addCardOnTop(card(2));

        TestPile copy = new TestPile(original);

        assertEquals(original.size(), copy.size());
        assertNotSame(original.getPile(), copy.getPile());

        original.addCardOnTop(card(3));

        assertEquals(3, original.size());
        assertEquals(2, copy.size());
    }

    @Test
    void shuffleShouldKeepSameCardsAndSize() {
        TestPile pile = new TestPile();
        for (int i = 1; i <= 10; i++) {
            pile.addCardOnTop(card(i));
        }

        Map<Integer, Integer> before = countByNumber(pile.getPile());

        pile.publicShuffle();

        Map<Integer, Integer> after = countByNumber(pile.getPile());
        assertEquals(before, after);
        assertEquals(10, pile.size());
    }

    private Map<Integer, Integer> countByNumber(List<Card> cards) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (Card c : cards) {
            counts.merge(c.getCardNumber(), 1, Integer::sum);
        }
        return counts;
    }

}

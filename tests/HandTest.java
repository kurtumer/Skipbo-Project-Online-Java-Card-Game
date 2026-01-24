package tests;

import local.model.Card;
import local.model.exceptions.FullHandException;
import local.model.exceptions.HandIndexOutOfRangeException;
import local.model.piles.Hand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class HandTest {
    private Hand hand;

    @BeforeEach
    void setUp() {
        hand = new Hand();
    }

    private Card card(int number) {
        return new Card(number, Card.CardColor.RED);
    }

    @Test
    void newHandShouldStartEmptyAndNotFull() {
        assertTrue(hand.isEmpty());
        assertEquals(0, hand.size());
        assertFalse(hand.isFull());
    }

    @Test
    void addToHandShouldAddCardsUntilFull() {
        hand.addToHand(card(1));
        hand.addToHand(card(2));
        hand.addToHand(card(3));
        hand.addToHand(card(4));
        hand.addToHand(card(5));

        assertEquals(5, hand.size());
        assertTrue(hand.isFull());
        assertFalse(hand.isEmpty());
    }

    @Test
    void addToHandShouldThrowWhenHandIsFull() {
        for (int i = 1; i <= 5; i++) {
            hand.addToHand(card(i));
        }

        FullHandException ex = assertThrows(FullHandException.class,
                () -> hand.addToHand(card(6)));

        assertTrue(ex.getMessage().toLowerCase().contains("full"));
        assertEquals(5, hand.size());
    }

    @Test
    void getCardShouldReturnCorrectCardUsing1BasedIndex() {
        Card c1 = card(10);
        Card c2 = card(11);
        Card c3 = card(12);

        hand.addToHand(c1);
        hand.addToHand(c2);
        hand.addToHand(c3);

        assertSame(c1, hand.getCard(1));
        assertSame(c2, hand.getCard(2));
        assertSame(c3, hand.getCard(3));
    }

    @Test
    void getCardShouldThrowForIndexOutOfRange() {
        hand.addToHand(card(1));

        assertThrows(HandIndexOutOfRangeException.class, () -> hand.getCard(0));
        assertThrows(HandIndexOutOfRangeException.class, () -> hand.getCard(2));
        assertThrows(HandIndexOutOfRangeException.class, () -> hand.getCard(-5));
    }

    @Test
    void takeCardShouldRemoveAndReturnCorrectCardUsing1BasedIndex() {
        Card c1 = card(1);
        Card c2 = card(2);
        Card c3 = card(3);

        hand.addToHand(c1);
        hand.addToHand(c2);
        hand.addToHand(c3);

        Card taken = hand.takeCard(2);

        assertSame(c2, taken);
        assertEquals(2, hand.size());

        assertSame(c1, hand.getCard(1));
        assertSame(c3, hand.getCard(2));
    }

    @Test
    void takeCardShouldThrowForIndexOutOfRange() {
        hand.addToHand(card(1));

        assertThrows(HandIndexOutOfRangeException.class, () -> hand.takeCard(0));
        assertThrows(HandIndexOutOfRangeException.class, () -> hand.takeCard(2));
    }

    @Test
    void drawShouldAddCardEvenBeyondMaxSize_currentImplementation() {
        for (int i = 1; i <= 6; i++) {
            hand.draw(card(i));
        }

        assertEquals(6, hand.size());
        assertTrue(hand.isFull(), "Hand reports full when size >= 5.");
    }

    @Test
    void deepCopyShouldCreateIndependentHand() {
        Hand original = new Hand();
        original.addToHand(card(1));
        original.addToHand(card(2));
        original.addToHand(card(3));

        Hand copy = original.deepCopy();

        assertEquals(original.size(), copy.size());
        assertSame(original.getCard(1), copy.getCard(1));
        assertSame(original.getCard(2), copy.getCard(2));
        assertSame(original.getCard(3), copy.getCard(3));


        original.takeCard(1);

        assertNotEquals(original.size(), copy.size());
        assertEquals(3, copy.size());
    }

}

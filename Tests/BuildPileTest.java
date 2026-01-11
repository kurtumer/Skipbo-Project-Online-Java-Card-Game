package Tests;

import Model.Card;
import Model.piles.BuildPile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BuildPileTest {

    private Card normalCard(int number) {
        return new Card(number, Card.CardColor.RED);
    }

    private Card wildCard() {

        return new Card(0, Card.CardColor.WILD);
    }

    @Test
    void newPileShouldStartEmptyAndExpectOne() {
        BuildPile pile = new BuildPile();

        assertEquals(1, pile.expectedNextValue());
        assertFalse(pile.isFull());
        assertFalse(pile.isComplete());
    }

    @Test
    void expectedNextValueShouldIncreaseAfterPlacingCards() {
        BuildPile pile = new BuildPile();

        pile.placeCard(normalCard(1));
        assertEquals(2, pile.expectedNextValue());

        pile.placeCard(normalCard(2));
        assertEquals(3, pile.expectedNextValue());
    }

    @Test
    void canPlaceCardShouldReturnFalseForNull() {
        BuildPile pile = new BuildPile();
        assertFalse(pile.canPlaceCard(null));
    }

    @Test
    void canPlaceCardShouldAllowCorrectNextNumber() {
        BuildPile pile = new BuildPile();

        assertTrue(pile.canPlaceCard(normalCard(1)));
        pile.placeCard(normalCard(1));

        assertTrue(pile.canPlaceCard(normalCard(2)));
        assertFalse(pile.canPlaceCard(normalCard(3)));
    }

    @Test
    void canPlaceCardShouldAllowWildCardWhenNotFull() {
        BuildPile pile = new BuildPile();

        assertTrue(pile.canPlaceCard(wildCard()));
        pile.placeCard(wildCard());

        assertEquals(2, pile.expectedNextValue());
    }

    @Test
    void placeCardShouldThrowNullPointerExceptionForNull() {
        BuildPile pile = new BuildPile();

        NullPointerException ex = assertThrows(NullPointerException.class, () -> pile.placeCard(null));
        assertTrue(ex.getMessage().contains("card"));
    }

    @Test
    void placeCardShouldThrowIllegalArgumentExceptionForWrongNumber() {
        BuildPile pile = new BuildPile();

        assertThrows(IllegalArgumentException.class, () -> pile.placeCard(normalCard(2)));

        assertEquals(1, pile.expectedNextValue());
    }

    @Test
    void pileShouldBecomeCompleteAndFullAtTwelveCards() {
        BuildPile pile = new BuildPile();

        for (int i = 1; i <= 12; i++) {
            assertTrue(pile.canPlaceCard(normalCard(i)));
            pile.placeCard(normalCard(i));
        }

        assertTrue(pile.isComplete());
        assertTrue(pile.isFull());

        assertFalse(pile.canPlaceCard(normalCard(12)));
        assertFalse(pile.canPlaceCard(normalCard(1)));
        assertFalse(pile.canPlaceCard(wildCard()));
    }

    @Test
    void deepCopyShouldCreateIndependentPile() {
        BuildPile original = new BuildPile();
        original.placeCard(normalCard(1));
        original.placeCard(normalCard(2));

        BuildPile copy = original.deepCopy();

        assertEquals(original.expectedNextValue(), copy.expectedNextValue());

        original.placeCard(normalCard(3));
        assertNotEquals(original.expectedNextValue(), copy.expectedNextValue());

        assertTrue(copy.canPlaceCard(normalCard(3)));
    }
}

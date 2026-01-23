package Tests;

import Local.Model.Card;
import Local.Model.exceptions.InvalidPlacementException;
import Local.Model.piles.BuildPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BuildPileTest {
    private BuildPile pile;

    @BeforeEach
    void setUp() {
        pile = new BuildPile();
    }

    private Card normalCard(int number) {
        return new Card(number, Card.CardColor.RED);
    }

    private Card wildCard() {

        return new Card(0, Card.CardColor.WILD);
    }

    @Test
    void newPileShouldStartEmptyAndExpectOne() {
        assertEquals(1, pile.expectedNextValue());
        assertFalse(pile.isFull());
        assertFalse(pile.isComplete());
    }

    @Test
    void expectedNextValueShouldIncreaseAfterPlacingCards() {
        pile.placeCard(normalCard(1));
        assertEquals(2, pile.expectedNextValue());

        pile.placeCard(normalCard(2));
        assertEquals(3, pile.expectedNextValue());
    }

    @Test
    void canPlaceCardShouldReturnFalseForNull() {
        assertFalse(pile.canPlaceCard(null));
    }

    @Test
    void canPlaceCardShouldAllowCorrectNextNumber() {
        assertTrue(pile.canPlaceCard(normalCard(1)));
        pile.placeCard(normalCard(1));

        assertTrue(pile.canPlaceCard(normalCard(2)));
        assertFalse(pile.canPlaceCard(normalCard(3)));
    }

    @Test
    void canPlaceCardShouldAllowWildCardWhenNotFull() {
        assertTrue(pile.canPlaceCard(wildCard()));
        pile.placeCard(wildCard());

        assertEquals(2, pile.expectedNextValue());
    }

    @Test
    void placeCardShouldThrowNullPointerExceptionForNull() {
        NullPointerException ex = assertThrows(NullPointerException.class, () -> pile.placeCard(null));
        assertTrue(ex.getMessage().contains("card"));
    }

    @Test
    void placeCardShouldThrowForWrongNumber() {
        assertThrows(InvalidPlacementException.class, () -> pile.placeCard(normalCard(2)));

        assertEquals(1, pile.expectedNextValue());
    }

    @Test
    void pileShouldBecomeCompleteAndFullAtTwelveCards() {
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
    void placeCardShouldThrowWhenPileIsFull() {
        for (int i = 1; i <= 12; i++) {
            pile.placeCard(normalCard(i));
        }

        assertThrows(InvalidPlacementException.class, () -> pile.placeCard(wildCard()));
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

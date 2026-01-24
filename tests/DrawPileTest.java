package tests;

import local.model.Card;
import local.model.piles.DrawPile;
import local.model.piles.CompletedPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DrawPileTest {

    private DrawPile drawPile;

    @BeforeEach
    void setUp() {
        drawPile = new DrawPile();
    }

    @Test
    void createMainDeck_ShouldInitializeDeckWithCorrectNumberOfCards() {
        drawPile.createMainDeck(); // Reinitialize to ensure consistency
        int totalCards = drawPile.getPile().size();
        assertEquals(162, totalCards, "The total number of cards should be 162.");
    }

    @Test
    void createMainDeck_ShouldContainCorrectCardDistribution() {
        drawPile.createMainDeck(); // Reinitialize to ensure consistency

        long blueCards = drawPile.getPile().stream()
                .filter(card -> card.getCardColor() == Card.CardColor.BLUE)
                .count();
        long redCards = drawPile.getPile().stream()
                .filter(card -> card.getCardColor() == Card.CardColor.RED)
                .count();
        long yellowCards = drawPile.getPile().stream()
                .filter(card -> card.getCardColor() == Card.CardColor.YELLOW)
                .count();
        long greenCards = drawPile.getPile().stream()
                .filter(card -> card.getCardColor() == Card.CardColor.GREEN)
                .count();
        long wildCards = drawPile.getPile().stream()
                .filter(card -> card.getCardColor() == Card.CardColor.WILD)
                .count();

        assertEquals(36, blueCards, "There should be 36 blue cards.");
        assertEquals(36, redCards, "There should be 36 red cards.");
        assertEquals(36, yellowCards, "There should be 36 yellow cards.");
        assertEquals(36, greenCards, "There should be 36 green cards.");
        assertEquals(18, wildCards, "There should be 18 wild cards.");

        // Extra: all wilds should have number -1
        assertTrue(drawPile.getPile().stream()
                        .filter(Card::isWild)
                        .allMatch(c -> c.getCardNumber() == -1),
                "All wild cards should have cardNumber = -1");
    }

    @Test
    void createMainDeck_NonWildCardsShouldHaveNumbers1to12() {
        drawPile.createMainDeck();

        assertTrue(drawPile.getPile().stream()
                        .filter(c -> !c.isWild())
                        .allMatch(c -> c.getCardNumber() >= 1 && c.getCardNumber() <= 12),
                "All non-wild cards must have cardNumber in [1..12]");
    }

    @Test
    void deepCopy_ShouldHaveSameSizeAndSameOrder() {
        drawPile.clear();

        // Build known order (bottom -> top)
        drawPile.addCardOnTop(new Card(1, Card.CardColor.BLUE));
        drawPile.addCardOnTop(new Card(2, Card.CardColor.RED));
        drawPile.addCardOnTop(new Card(-1, Card.CardColor.WILD));
        drawPile.addCardOnTop(new Card(12, Card.CardColor.GREEN)); // top

        DrawPile copy = drawPile.deepCopy();

        assertEquals(drawPile.size(), copy.size(), "Copy must have same size");

        List<Card> originalList = drawPile.getPile();
        List<Card> copyList = copy.getPile();

        for (int i = 0; i < originalList.size(); i++) {
            Card o = originalList.get(i);
            Card c = copyList.get(i);

            assertEquals(o.getCardNumber(), c.getCardNumber(), "Card number differs at index " + i);
            assertEquals(o.getCardColor(), c.getCardColor(), "Card color differs at index " + i);
        }
    }

    @Test
    void deepCopy_ShouldBeIndependentList() {
        drawPile.clear();

        drawPile.addCardOnTop(new Card(1, Card.CardColor.BLUE));
        drawPile.addCardOnTop(new Card(2, Card.CardColor.RED));
        drawPile.addCardOnTop(new Card(3, Card.CardColor.GREEN));

        DrawPile copy = drawPile.deepCopy();

        // Modify original pile (list) and ensure copy doesn't change
        drawPile.addCardOnTop(new Card(-1, Card.CardColor.WILD));

        assertEquals(4, drawPile.size(), "Original should have 4 cards after adding one");
        assertEquals(3, copy.size(), "Copy should remain 3 cards (independent list)");
    }

    @Test
    void deepCopy_CardsAreSameReferences_CurrentImplementation() {
        drawPile.clear();

        Card shared = new Card(7, Card.CardColor.YELLOW);
        drawPile.addCardOnTop(shared);

        DrawPile copy = drawPile.deepCopy();

        // Your deepCopy uses addAll -> it copies references (shallow copy of cards)
        assertSame(drawPile.getPile().get(0), copy.getPile().get(0),
                "Current deepCopy copies Card references (shallow copy).");
    }

    @Test
    void refillFromMovesAllCardsAndEmptiesSource() {
        drawPile.clear();
        CompletedPile source = new CompletedPile();
        Card c1 = new Card(1, Card.CardColor.BLUE);
        Card c2 = new Card(2, Card.CardColor.RED);
        Card c3 = new Card(-1, Card.CardColor.WILD);
        source.draw(c1);
        source.draw(c2);
        source.draw(c3);

        drawPile.refillFrom(source);

        assertEquals(0, source.size());
        assertEquals(3, drawPile.size());
        assertTrue(drawPile.getPile().contains(c1));
        assertTrue(drawPile.getPile().contains(c2));
        assertTrue(drawPile.getPile().contains(c3));
    }

    @Test
    void takeTopCardReturnsLastAddedCard() {
        drawPile.clear();
        Card c1 = new Card(1, Card.CardColor.GREEN);
        Card c2 = new Card(2, Card.CardColor.YELLOW);
        drawPile.addCardOnTop(c1);
        drawPile.addCardOnTop(c2);

        assertSame(c2, drawPile.takeTopCard());
        assertEquals(1, drawPile.size());
        assertSame(c1, drawPile.takeTopCard());
        assertTrue(drawPile.isEmpty());
    }
}

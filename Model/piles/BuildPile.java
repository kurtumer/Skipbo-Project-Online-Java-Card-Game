package Model.piles;

import Model.Card;
import java.util.Objects;


public class BuildPile extends Pile {
    private final int MAX_SIZE = 12;


    public BuildPile() { super(); }

    @Override
    public void draw(Card card) {
        placeCard(card);
    }

    public BuildPile(BuildPile other) {super(other);}

    public BuildPile deepCopy() {
        return new BuildPile(this);
    }
    /**
     * Check before initializing new BuilddPile/ method clear;
     * @return true if size of stack is 12 (so cards there are 1, 2, 3, 4, ... 11, 12)
     */
    public boolean isFull() {
        return size() >= MAX_SIZE;
    }

    /**
     * to check next card that can be placed
     * @return expected next card value
     */
    public int expectedNextValue() {
        return size() + 1;
    }

    /**
     * to check if pile can be removed
     * @return true if size is 12
     */
    public boolean isComplete() {
        return size() == 12;
    }

    /**
     * Check weather card can be placed to the cards stack
     * @param card
     * @return
     */
    public boolean canPlaceCard(Card card) {
        if (card == null) return false;
        if (isFull()) return false;

        int expected = expectedNextValue();
        return card.isWild() || card.getCardNumber() == expected;
    }

    /**
     * places the valid card to the stack
     * if it's a wild add new Card with expected index and color yellow
     * @param card
     */
    public void placeCard(Card card) {
        Objects.requireNonNull(card, "card");
        if (!canPlaceCard(card)) {
            throw new IllegalArgumentException("Card cannot be placed. Expected "
                    + expectedNextValue() + ", got " + card);
        }

        if (card.isWild()) {
            // Better than YELLOW: don't invent a normal color for a wild
            addCardOnTop(new Card(expectedNextValue(), Card.CardColor.YELLOW));
        } else {
            addCardOnTop(card);
        }

    }
}

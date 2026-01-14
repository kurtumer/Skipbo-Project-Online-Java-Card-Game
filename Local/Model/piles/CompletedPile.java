package Local.Model.piles;

import Local.Model.Card;

import java.util.Objects;

/**
 * A CompletedPile represents a specialized type of {@link Pile}. It is used to manage a pile
 * of cards where completed actions or groups of cards may be stored. This class supports
 * adding cards to the pile and can create deep copies of itself.
 */
public class CompletedPile extends Pile {

    /**
     * Constructs an empty CompletedPile.
     */
    public CompletedPile() {
        super();
    }

    /**
     * Copy constructor that creates a deep copy of another CompletedPile.
     *
     * @param other the pile to copy
     *
     */
    public CompletedPile(CompletedPile other) {
        super(other);
    }


    /**
     * Adds a card on top of this completed pile.
     *
     * The card must not be null.
     *
     * @param card the card to add
     *
     */
    @Override
    public void draw(Card card) {
        addCardOnTop(Objects.requireNonNull(card, "card"));
    }


    /**
     * Creates a deep copy of this CompletedPile.
     *
     * @return a new CompletedPile containing the same cards
     */
    public CompletedPile deepCopy() {
        return new CompletedPile(this);
    }
}
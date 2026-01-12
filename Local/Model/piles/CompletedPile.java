package Local.Model.piles;

import Local.Model.Card;

import java.util.Objects;

/**
 * A CompletedPile represents a specialized type of {@link Pile}. It is used to manage a pile
 * of cards where completed actions or groups of cards may be stored. This class supports
 * adding cards to the pile and can create deep copies of itself.
 */
public class CompletedPile extends Pile {
    public CompletedPile() {
        super();
    }


    public CompletedPile(CompletedPile other) {
        super(other);
    }

    @Override
    public void draw(Card card) {
        addCardOnTop(Objects.requireNonNull(card, "card"));
    }

    public CompletedPile deepCopy() {
        return new CompletedPile(this);
    }
}
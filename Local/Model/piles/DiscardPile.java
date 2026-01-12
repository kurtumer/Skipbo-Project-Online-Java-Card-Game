package Local.Model.piles;

import Local.Model.Card;
import java.util.Objects;

public class DiscardPile extends Pile {

    /**
     * constructor
     */
    public DiscardPile() {
        super();
    }

    @Override
    public void draw(Card card) {
        discard(card);
    }

    /**
     * Deep copy constructor
     * @param other
     */
    public DiscardPile(DiscardPile other) {
        super(other);
    }

    /** Put a card onto discard pile */
    public void discard(Card card) {
        addCardOnTop(Objects.requireNonNull(card, "card"));
    }

    /** If rules allow using discard as a source */
    public Card takeTop() {
        return drawTopCard();
    }
}

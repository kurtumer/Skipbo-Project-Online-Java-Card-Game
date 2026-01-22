package Local.Model.piles;

import Local.Model.Card;
import Local.Model.exceptions.NegativeCountOfCardsException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public abstract class Pile {
    protected final ArrayList<Card> pile;

    /**
     * Constructs an empty pile.
     */
    public Pile() {
        this.pile = new ArrayList<>();
    }

    /**
     * Copy constructor that performs a shallow element copy of the underlying card list.
     *
     * @param other the pile to copy
     * @throws NullPointerException if other is null
     */
    protected Pile(Pile other) {
        Objects.requireNonNull(other, "other");
        this.pile = new ArrayList<>(other.pile);
    }

    /**
     * Convenience method that draws cards from this pile into a hand-like list until it has 5 cards.
     *
     * @param handDeck the target list representing a player's hand
     * @throws NullPointerException if handDeck is null
     */
    public void cardDrawToHand(ArrayList<Card> handDeck) {
        drawCardsToList(handDeck, 5);
    }

    /**
     * Returns a read-only view of the internal pile list.
     *
     * @return pile, the internal card list (top card is the last element)
     */
    public List<Card> getPile() {
        return pile;
    }

    /**
     * Returns the number of cards in the pile.
     *
     * @return the pile size
     */
    public int size() {
        return pile.size();
    }

    /**
     * Indicates whether this pile contains no cards.
     *
     * @return true if empty, false otherwise
     */
    public boolean isEmpty() {
        return pile.isEmpty();
    }

    /**
     * Returns the top card without removing it.
     *
     * @return the top card, or null if the pile is empty
     */
    public Card peekTopCard() {
        if (pile.isEmpty()) {
            return null;
        }
        return pile.get(pile.size() - 1);
    }

    public void addCardOnTop(Card card) {
        pile.add(card);
    }

    /**
     * removes and returns top card
     *
     * @return
     */
    protected Card drawTopCard() {
        if (pile.isEmpty()) {
            return null;
        }
        return pile.remove(pile.size() - 1);
    }

    protected void shuffle() {
        Collections.shuffle(pile, ThreadLocalRandom.current());
    }

    /**
     * Draw up to count cards into target. Returns number drawn.
     */
    public void drawCardsToList(List<Card> target, int count) {
        Objects.requireNonNull(target, "target");
        if (count < 0) throw new NegativeCountOfCardsException("count must be >= 0");

        int drawn = 0;
        while (drawn < count && !pile.isEmpty()) {
            target.add(drawTopCard());
            drawn++;
        }
    }

    /** Moves all cards from this pile to the target pile, top to top. */
    public void moveAllTo(Pile target) {
        Objects.requireNonNull(target, "target");
        while (!pile.isEmpty()) {
            target.addCardOnTop(drawTopCard());
        }
    }

    public void clear() {
        pile.clear();
    }

    public abstract void draw(Card card);
}

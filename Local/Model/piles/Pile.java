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

    public Pile() {
        this.pile = new ArrayList<>();
    }

    protected Pile(Pile other) {
        Objects.requireNonNull(other, "other");
        this.pile = new ArrayList<>(other.pile);
    }

    public void cardDrawToHand(ArrayList<Card> handDeck) {
        drawCardsToList(handDeck, 5);
    }

    public List<Card> getPile() {
        return pile;
    }

    public int size() {
        return pile.size();
    }

    public boolean isEmpty() {
        return pile.isEmpty();
    }

    /**
     * in order to display so players can see the top card
     *
     * @return null if cards are empty, otherwise return Last(top) card
     */
    public Card peekTopCard() {
        if (pile.isEmpty()) {
            return null;
        }
        return pile.get(pile.size() - 1);
    }

    public ArrayList<Card> peekLastCards() {
        ArrayList<Card> result = new ArrayList<>();
        for (int i = pile.size() - 1; i >= 0 && result.size() < 3; i--) {
            result.add(pile.get(i));
        }
        return result;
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

package Model.piles;

import Model.Card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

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
        return (pile.isEmpty()) ? null : pile.getLast();
    }

    //TODO make the peek up to 3 last cards for the discard pile
    public ArrayList<Card> peekLastCards() {
       return null;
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
        return pile.removeLast();
    }

    protected void shuffle() {
        Collections.shuffle(pile);
    }

    /**
     * Draw up to count cards into target. Returns number drawn.
     */
    public void drawCardsToList(List<Card> target, int count) {
        Objects.requireNonNull(target, "target");
        if (count < 0) throw new IllegalArgumentException("count must be >= 0");

        int drawn = 0;
        while (drawn < count && !pile.isEmpty()) {
            target.add(drawTopCard());
            drawn++;
        }
    }

    public void clear() {
        pile.clear();
    }

    public boolean canPlace(Card card){
        return false;
    }

    public abstract void draw(Card card);
}
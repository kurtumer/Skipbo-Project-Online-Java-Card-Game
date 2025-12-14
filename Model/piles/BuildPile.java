package Model.piles;

import Model.Card;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class BuildPile {
    private final List<Card> cards;
    private final int MAX_SIZE = 12;


    public BuildPile() {
        this.cards = new ArrayList<>();
    }

    /**
     * Check before initializing new BuilddPile/ method clear;
     * @return true if size of stack is 12 (so cards there are 1, 2, 3, 4, ... 11, 12)
     */
    public boolean isFull() {
        return cards.size() == MAX_SIZE;
    }

    /**
     * in order to display so players can see the top card
     * @return null if cards are empty, otherwise return Last(top) card
     */
    public Card getTopCard() {
        if (cards.isEmpty()) {
            return null;
        } else return cards.getLast();
    }

    /**
     *
     * @return if empty
     */

    public boolean isEmpty() {
        return cards.isEmpty();
    }

    /**
     * to check next card that can be placed
     * @return expected next card value
     */
    public int expectedNextValue() {
        return size() + 1;
    }

    /**
     * size getter;
     * @return size of the pile
     */
    public int size() {
        if (size() > 12) throw new IllegalArgumentException(); // make a new exception
        return cards.size();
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
        if (card == null) {
            return false;
        }
        if (isFull()) {
            return false;
        }

        int next = expectedNextValue();

        if (card.isWild()) {
            return true;
        }
        return card.getCardNumber() == next;
    }

    /**
     * places the valid card to the stack
     * if it's a wild add new Card with expected index and color yellow
     * @param card
     */
    public void placeCard(Card card) {
        if (canPlaceCard(card)) {
            if (!card.isWild()) {
                cards.add(card);
            } else cards.add(new Card(expectedNextValue(), Card.CardColor.YELLOW));

        } else throw new IllegalArgumentException("Card " + card.getCardNumber() + " cannot be placed");
    }

    /**
     * peeks top card of the pile even if its empty
     * @return
     */
    public Optional<Card> peek() {
        if (cards.isEmpty()) return Optional.empty();
        return Optional.of(cards.getLast());
    }

    /**
     * restart the pile
     */
    public void clear() {
        cards.clear();
    }

    /**
     * deepCopy of BuildPile
     * @return
     */
    public BuildPile deepCopy() {
        BuildPile copy = new BuildPile();
        copy.cards.addAll(this.cards);   // OK if Card is immutable
        return copy;
    }

}

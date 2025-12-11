package GameLogic;

import java.util.ArrayList;
import java.util.List;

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
     * to check next card that can be placed
     * @return expected next card value
     */
    public int expectedNextValue() {
        return cards.size() + 1;
    }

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

    public void placeCard(Card card) {
        if (canPlaceCard(card)) {
            cards.add(card);
        } else throw new IllegalArgumentException("Card " + card.getCardNumber() + " cannot be placed");
    }


}

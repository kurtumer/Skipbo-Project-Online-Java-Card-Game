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

    public Card getTopCard() {
        if (cards.isEmpty()) {
            return null;
        } else return cards.getLast();
    }

}

package Model.piles;

import Model.Card;

import java.util.*;

public class Hand extends Pile {
    private final int MAX_SIZE = 5;
    private final List<Card> cards = new ArrayList<>(MAX_SIZE); //maybe arraylist

    public Hand(){
        super();
    }
    /**
     * @return the amount of cards in the hand
     */
    public int getSize(){
        return getNumberOfCards();
    }


    public void addCard(Card card){
        addCardOnTop(card);
    }

    /**
     * Checks if the hand is empty;
     * @return true if the hand is empty
     */
    public boolean isEmpty(){
        return cards.isEmpty();
    }
    /**
     * Checks if the hand is empty;
     * @return true if the hand is empty
     */
    public boolean isFull(){
        return size() >= MAX_SIZE;
    }



    public int size() {
        if (size() > 5) throw new IllegalArgumentException(); // make a new exception
        return cards.size();
    }

    public Hand deepCopy() {
        Hand copy = new Hand();  // will create main deck -> we must wipe it
        copy.pile.clear();               // IMPORTANT: remove the freshly created deck
        copy.pile.addAll(this.pile);     // copy current state (order preserved)
        return copy;
    }


}

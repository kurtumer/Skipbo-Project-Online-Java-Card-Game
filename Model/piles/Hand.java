package Model.piles;

import Model.Card;

import java.util.List;

public class Hand extends Pile {
    private static final int CARD_NUMBERS = 5;
    private final int MAX_SIZE = 5;
    //private final List<Card> cards; //maybe arraylist

    public Hand(){
        super();
    }

    public void addCard(){
    }
    public void removeCard(){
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

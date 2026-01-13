package Local.Model.piles;

import Local.Model.Card;
import Local.Model.exceptions.FullHandException;
import Local.Model.exceptions.HandIndexOutOfRangeException;

public class Hand extends Pile {
    private final int MAX_SIZE = 5;

    public Hand(){
        super();
    }
    public Hand deepCopy() { return new Hand(this); } // add copy-ctor, reuse Pile copy
    public Hand(Hand other) { super(other); }


    public void addToHand(Card card) {
        if (isFull()) throw new FullHandException("Hand is full");
        addCardOnTop(card);
    }

    /** true if there are no cards in hand */
    @Override
    public boolean isEmpty() {
        return super.isEmpty(); // uses pile
    }

    /** true if hand already has 5 cards */
    public boolean isFull() {
        return size() >= MAX_SIZE;
    }

    /**
     * @return the amount of cards in the hand
     */

    public Card takeCard(int index1based) {
        if (index1based < 1 || index1based > pile.size()) {
            throw new HandIndexOutOfRangeException("Hand index out of range: " + index1based);
        }
        return pile.remove(index1based - 1);
    }

    public Card getCard(int index1based) {
        if (index1based < 1 || index1based > pile.size()) {
            throw new HandIndexOutOfRangeException("Hand index out of range: " + index1based);
        }
        return pile.get(index1based - 1); // 1-based -> 0-based
    }


    public void draw(Card card) {
        pile.add(card);
    }
}

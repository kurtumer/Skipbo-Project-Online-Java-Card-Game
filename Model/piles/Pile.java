package Model.piles;

import Model.Card;

import java.util.ArrayList;
import java.util.Collections;

public abstract class Pile {
    protected ArrayList<Card> pile = new ArrayList<>();
    private int numberOfCards;

    public void cardDrawToHand(ArrayList<Card> handDeck){
        drawCardsToList(handDeck, 5);
    }

    public Pile(){}

    public int getNumberOfCards() {
        return pile.size();
    }


    public boolean isEmpty(){
        return pile.isEmpty();
    }


    public Card peekTopCard(){
        if (pile.isEmpty()){
            return null;
        }
        return pile.getLast();
    }

    public void addCardOnTop(Card card){
        pile.add(card);
    }

    public Card drawTopCard(){
        if (pile.isEmpty()){
            return null;
        }
        Card top = pile.removeLast();
        return top;
    }

    public void shuffle(){
        Collections.shuffle(pile);
    }

    public void drawCardsToList(ArrayList<Card> target, int count) {
        int cardsToDraw = Math.min(count, pile.size());
        for (int i = 0; i < cardsToDraw; i++){
            target.add(drawTopCard()); // reuse method
        }
    }

    public boolean moveTopCardTo(Pile target) {
        Card c = drawTopCard();
        if (c == null) return false;
        target.addCardOnTop(c);
        return true;
    }

    public java.util.List<Card> getCardsReadOnly() {
        return java.util.Collections.unmodifiableList(pile);
    }

    public boolean canDraw(int n) {
        return pile.size() >= n;
    }

    public void clear() {
        pile.clear();
    }




}

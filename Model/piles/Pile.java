package Model.piles;

import Model.Card;

import java.util.ArrayList;
import java.util.Collections;

public abstract class Pile {
    protected ArrayList<Card> pile = new ArrayList<>();
    private int numberOfCards;



    public void cardDrawToHand(ArrayList<Card> handDeck){

        int cardsToDraw = Math.min(5, pile.size());

        for (int i = 0; i < cardsToDraw; i++){
            Card topCard = pile.remove(pile.size() -1);
            handDeck.add(topCard);
        }

    }

    public Pile(){}

    public int getNumberOfCards() {
        return numberOfCards;
    }


    public boolean isEmpty(){
        return pile.isEmpty();
    }

    public int size(){
        return pile.size();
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
}

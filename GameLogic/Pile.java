package GameLogic;

import java.util.ArrayList;
import java.util.Collections;

public abstract class Pile {
    protected ArrayList<Card> pile = new ArrayList<>();
    private static final int CARD_NUMBERS = 12;
    private static final int WILD_CARDS = 18;
    private int numberOfCards;

    public void createPile(){
        pile.clear();
        for (int i = 1; i <= CARD_NUMBERS; i++){
            pile.add(new Card(i, Card.CardColor.BLUE));
        }

        for (int i = 1; i <= CARD_NUMBERS; i++){
            pile.add(new Card(i, Card.CardColor.RED));
        }

        for (int i = 1; i <= CARD_NUMBERS; i++){
            pile.add(new Card(i, Card.CardColor.YELLOW));
        }

        for (int i = 1; i <= CARD_NUMBERS; i++){
            pile.add(new Card(i, Card.CardColor.GREEN));
        }

        for (int i = 1; i <= WILD_CARDS; i++){
            pile.add(new Card(-1, Card.CardColor.WILD));
        }

        Collections.shuffle(pile);
    }

    public void cardDrawToHand(ArrayList<Card> handDeck){

        int cardsToDraw = Math.min(5, pile.size());

        for (int i = 0; i < cardsToDraw; i++){
            Card topCard = pile.remove(pile.size() -1);
            handDeck.add(topCard);
        }

    }

    public Pile(int numberOfCards){
        setNumberOfCards(numberOfCards);
    }

    public int getNumberOfCards() {
        return numberOfCards;
    }

    public void setNumberOfCards(int numberOfCards) {
        this.numberOfCards = numberOfCards;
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
        return pile.get(pile.size()-1);
    }

    public void addCardOnTop(Card card){
        pile.add(card);
    }

    public Card drawTopCard(){
        if (pile.isEmpty()){
            return null;
        }
        Card top = pile.remove(pile.size()-1);
        return top;
    }

    public void shuffle(){
        Collections.shuffle(pile);
    }
}

package GameLogic;

import java.util.ArrayList;
import java.util.Collections;

public class Deck {
    ArrayList<Card> deck = new ArrayList<>();
    private static final int CARD_NUMBERS = 12;
    private static final int WILD_CARDS = 18;
    private int numberOfCards;

    public void createDeck(){
        for (int i = 1; i <= CARD_NUMBERS; i++){
            deck.add(new Card(i, Card.CardColor.BLUE));
        }

        for (int i = 1; i <= CARD_NUMBERS; i++){
            deck.add(new Card(i, Card.CardColor.RED));
        }

        for (int i = 1; i <= CARD_NUMBERS; i++){
            deck.add(new Card(i, Card.CardColor.YELLOW));
        }

        for (int i = 1; i <= CARD_NUMBERS; i++){
            deck.add(new Card(i, Card.CardColor.GREEN));
        }

        for (int i = 1; i <= WILD_CARDS; i++){
            deck.add(new Card(i, Card.CardColor.WILD));
        }

        Collections.shuffle(deck);
    }

    public void cardDrawToHand(ArrayList<Card> handDeck){

        for (int i = 0; i < 5; i++){
            handDeck.add(deck.get(deck.size()));
            deck.remove(deck.get(deck.size()));
        }

    }

    public Deck(int numberOfCards){
        setNumberOfCards(numberOfCards);
    }

    public int getNumberOfCards() {
        return numberOfCards;
    }

    public void setNumberOfCards(int numberOfCards) {
        this.numberOfCards = numberOfCards;
    }
}

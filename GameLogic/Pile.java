package GameLogic;

import java.util.ArrayList;
import java.util.Collections;

public class Pile {
    ArrayList<Card> pile = new ArrayList<>();
    private static final int CARD_NUMBERS = 12;
    private static final int WILD_CARDS = 18;
    private int numberOfCards;

    public void createDeck(){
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
            pile.add(new Card(i, Card.CardColor.WILD));
        }

        Collections.shuffle(pile);
    }

    public void cardDrawToHand(ArrayList<Card> handDeck){

        for (int i = 0; i < 5; i++){
            handDeck.add(pile.get(pile.size()));
            pile.remove(pile.get(pile.size()));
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
}

package Model.piles;

import Model.Card;

import java.util.Collections;

public class DrawPile extends Pile {
    private static final int CARD_NUMBERS = 12;
    private static final int WILD_CARDS = 18;
    private static final int COPIES_PER_NUMBER = 12; // if your spec needs it

    public DrawPile() { this(true); }

    public DrawPile(boolean createDeck) {
        super();
        if (createDeck) createMainDeck();
    }

    /**
     * deep copy constructor
     * @param other
     */
    public DrawPile(DrawPile other) {
        super(other);
    }



    public void createMainDeck() {
        clear();
        for (int copy = 0; copy < COPIES_PER_NUMBER; copy++) {
            for (int i = 1; i <= CARD_NUMBERS; i++) {
                addCardOnTop(new Card(i, Card.CardColor.BLUE));
                addCardOnTop(new Card(i, Card.CardColor.RED));
                addCardOnTop(new Card(i, Card.CardColor.YELLOW));
                addCardOnTop(new Card(i, Card.CardColor.GREEN));
            }
        }
        for (int i = 0; i < WILD_CARDS; i++) {
            addCardOnTop(new Card(-1, Card.CardColor.WILD));
        }
        shuffle();
    }

    public void refillFrom(Pile source) {
        while (!source.isEmpty()) {
            addCardOnTop(source.drawTopCard());
        }
        shuffle();
    }

    public void dealStock(StockPile stock, int count) {
        for (int i = 0; i < count; i++) {
            Card c = drawTopCard();
            if (c == null) break;
            stock.addCardOnTop(c);
        }
    }

    /**
     * deepCopy of draw pile
     * @return
     */
    public DrawPile deepCopy() {
        return new DrawPile(this);
    }


}

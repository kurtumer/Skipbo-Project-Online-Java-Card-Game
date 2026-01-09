package Model.piles;

import Model.Card;

import java.util.Collections;

public class DrawPile extends Pile {
    public DrawPile() {
        super();
        createMainDeck();
        shuffle();
    }

    @Override
    public void draw(Card card) {

    }

    private static final int CARD_NUMBERS = 12;
    private static final int WILD_CARDS = 18;

    public void createMainDeck(){
        pile.clear();

            for (int i = 1; i <= CARD_NUMBERS; i++){
                pile.add(new Card(i, Card.CardColor.BLUE));
                pile.add(new Card(i, Card.CardColor.RED));
                pile.add(new Card(i, Card.CardColor.YELLOW));
                pile.add(new Card(i, Card.CardColor.GREEN));
            }

        for (int i = 0; i < WILD_CARDS; i++){
            pile.add(new Card(-1, Card.CardColor.WILD));
        }

        Collections.shuffle(pile);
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
        DrawPile copy = new DrawPile();  // will create main deck -> we must wipe it
        copy.pile.clear();               // IMPORTANT: remove the freshly created deck
        copy.pile.addAll(this.pile);     // copy current state (order preserved)
        return copy;
    }



}

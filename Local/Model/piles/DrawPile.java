package Local.Model.piles;

import Local.Model.Card;

import java.util.Collections;

public class DrawPile extends Pile {
    public DrawPile() {
        super();
        createMainDeck();
        shuffle();
    }

    @Override
    public void draw(Card card) {
        addCardOnTop(card);
    }

    private static final int CARD_NUMBERS = 12;
    private static final int WILD_CARDS = 18;
    private static final int NUMBER_SETS = 3; // 3 * 4 colors * 12 numbers = 144 numbered cards

    public void createMainDeck(){
        pile.clear();

        for (int set = 0; set < NUMBER_SETS; set++) {
            for (int i = 1; i <= CARD_NUMBERS; i++){
                pile.add(new Card(i, Card.CardColor.BLUE));
                pile.add(new Card(i, Card.CardColor.RED));
                pile.add(new Card(i, Card.CardColor.YELLOW));
                pile.add(new Card(i, Card.CardColor.GREEN));
            }
        }

        for (int i = 0; i < WILD_CARDS; i++){
            pile.add(new Card(-1, Card.CardColor.WILD));
        }

        Collections.shuffle(pile);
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

    public void refillFrom(Pile source) {
        while (!source.isEmpty()) {
            addCardOnTop(source.drawTopCard());
        }
        shuffle(); }

    /** Adds cards to the draw pile and shuffles. */
    public void addCardsAndShuffle(Iterable<Card> cards) {
        if (cards == null) {
            return;
        }
        for (Card card : cards) {
            if (card != null) {
                addCardOnTop(card);
            }
        }
        shuffle();
    }

    /** Removes and returns the top card, or null if empty. */
    public Card takeTopCard() {
        return drawTopCard();
    }

}

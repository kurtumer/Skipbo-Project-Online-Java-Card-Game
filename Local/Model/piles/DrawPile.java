package Local.Model.piles;

import Local.Model.Card;

import java.util.Collections;

public class DrawPile extends Pile {

    /**
     * Constructs a new DrawPile by creating the full main deck and shuffling it.
     */
    public DrawPile() {
        super();
        createMainDeck();
        shuffle();
    }

    /**
     * Adds a card on top of this draw pile.
     *
     * @param card the card to place on top
     *
     */
    @Override
    public void draw(Card card) {
        addCardOnTop(card);
    }

    private static final int CARD_NUMBERS = 12;
    private static final int WILD_CARDS = 18;
    private static final int NUMBER_SETS = 3; // 3 * 4 colors * 12 numbers = 144 numbered cards


    /**
     * Creates a fresh full Skip-Bo deck in this pile and shuffles it.
     *
     */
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
     * Creates a deep copy of this DrawPile keeping the current card order.
     *
     * @return copy, a new DrawPile with the same cards in the same order
     */
    public DrawPile deepCopy() {
        DrawPile copy = new DrawPile();  // will create main deck -> we must wipe it
        copy.pile.clear();               // IMPORTANT: remove the freshly created deck
        copy.pile.addAll(this.pile);     // copy current state (order preserved)
        return copy;
    }

    /**
     * Refills this draw pile by moving all cards from a source pile into this pile,
     * then shuffles.
     *
     * @param source the pile to take cards from
     *
     */
    public void refillFrom(Pile source) {
        while (!source.isEmpty()) {
            addCardOnTop(source.drawTopCard());
        }
        shuffle(); }



    /**
     * Removes and returns the top card of this draw pile.
     *
     * @return the top card
     */
    public Card takeTopCard() {
        return drawTopCard();
    }

}

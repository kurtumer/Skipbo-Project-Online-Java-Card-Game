package Model.piles;

import Model.Card;

import java.util.ArrayList;

public class StockPile extends Pile{



    public StockPile() {
        super();
    }

    @Override
    public void draw(Card card) {
        pile.add(card);
    }

    public boolean isCompleted() {
        return isEmpty();
    }

    public Card playCard() {
        return drawTopCard();
    }



}

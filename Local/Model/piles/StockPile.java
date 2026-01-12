package Local.Model.piles;

import Local.Model.Card;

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

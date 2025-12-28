package Model.piles;

import Model.Card;

import java.util.ArrayList;

public class StockPile extends Pile{
    private static final int FROM_TWO_TO_FOUR = 30;
    private static final int FROM_FIVE_TO_SIX = 20;
    private int numberOfPlayers;

    public StockPile() {
        super();
    }

    public int getNumberOfPlayersPlayers(){
        return numberOfPlayers;
    }

    public void drawCardsToPlayers(){

    }

    public int getInitialStockSize(int numberOfPlayers) {
        if (numberOfPlayers >= 2 && numberOfPlayers <= 4) return FROM_TWO_TO_FOUR;
        if (numberOfPlayers >= 5 && numberOfPlayers <= 6) return FROM_FIVE_TO_SIX;
        return 0;
    }

    public void fillFromDrawPile(DrawPile drawPile, int numberOfPlayers) {
        int count = getInitialStockSize(numberOfPlayers);
        for (int i = 0; i < count; i++) {
            Card c = drawPile.drawTopCard();
            if (c == null) break;
            addCardOnTop(c);
        }
    }

    public boolean isCompleted() {
        return isEmpty();
    }

    public Card playCard() {
        return drawTopCard();
    }

}

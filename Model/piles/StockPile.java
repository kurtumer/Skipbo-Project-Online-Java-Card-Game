package Model.piles;

import Model.Card;

import java.util.ArrayList;

public class StockPile extends Pile{

    private int numberOfPlayers;

    public StockPile() {
        super();
    }

    public int getNumberOfPlayersPlayers(){
        return numberOfPlayers;
    }

    public void drawCardsToPlayers(){

    }

    public boolean isCompleted() {
        return isEmpty();
    }

    public Card playCard() {
        return drawTopCard();
    }

}

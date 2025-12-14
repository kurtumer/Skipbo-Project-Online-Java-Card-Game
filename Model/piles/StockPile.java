package Model.piles;

import Model.Card;

import java.util.ArrayList;

public class StockPile extends Pile{
    protected ArrayList<Card> stockPile = new ArrayList<>();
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



}

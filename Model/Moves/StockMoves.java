package Model.Moves;

public class StockMoves implements Moves {
    //moveStockToBuild(card, index){}

    private char action;
    private int stockIndex;
    public StockMoves(char action, int stockIndex){
        this.action = action;
        this.stockIndex = stockIndex;
    }

    public char getAction() {
        return action;
    }

    public int getStockIndex() {
        return stockIndex;
    }

    @Override
    public boolean endTurn(){
        return false;
    }
}

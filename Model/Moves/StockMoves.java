package Model.Moves;

public class StockMoves implements Moves {
    //moveStockToBuild(card, index){}

    private char action;
    private int buildIndex;
    public StockMoves(char action, int buildIndex){
        this.action = action;
        this.buildIndex = buildIndex;
    }
    //TODO: fix the indexes, cuz player write 1..4 and here its 0..3

    public char getAction() {
        return action;
    }


    //
    public int getBuildIndex() {
        return buildIndex;
    }

    @Override
    public boolean endTurn(){
        return false;
    }
}

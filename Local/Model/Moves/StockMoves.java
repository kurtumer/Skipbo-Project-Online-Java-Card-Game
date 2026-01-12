package Local.Model.Moves;

/**
 * Represents a move from stock to a build pile.
 * Build pile index is 0-based.
 */
public class StockMoves implements Moves {
    //moveStockToBuild(card, index){}

    private char action;
    private int buildIndex;
    public StockMoves(char action, int buildIndex){
        this.action = action;
        this.buildIndex = buildIndex;
    }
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

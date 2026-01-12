package Local.Model.Moves;

/**
 * Represents a single card move between piles.
 * Hand and discard pile indices are 1-based; build pile indices are 0-based.
 */
public class CardMoves implements Moves {

    //moveHandToDiscard(trg){}
    //moveHandToBuild(int handIndex, int buildIndex){}
    //moveDiscardToBuild( index discard, indexBuild){}

    private char fromPile;
    private int fromIndex;
    private char toPile;
    private int toIndex;
    public CardMoves(char fromPile, int fromIndex, char toPile, int toIndex){
        this.fromPile = fromPile;
        this.fromIndex = fromIndex;
        this.toPile = toPile;
        this.toIndex = toIndex;
    }

    public char getFromPile() {
        return fromPile;
    }

    public int getFromIndex() {
        return fromIndex;
    }

    public char getToPile() {
        return toPile;
    }

    public int getToIndex() {
        return toIndex;
    }

    @Override
    public boolean endTurn() {
        return fromPile == 'h' && toPile == 'd';
    }

}

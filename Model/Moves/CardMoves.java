package Model.Moves;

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

    //TODO: fix the indexes, cuz player write 1..4 and here its 0..3
    // TODO: and for Hand its 0..4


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

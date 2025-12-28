package Model.Moves;

public class CardMoves implements Moves {

    //moveHandToDiscard(trg){}
    //moveHandToBuild(int handIndex, int buildIndex){}
    //moveDiscardToBuild( index discard, indexBuild){}

    private char fromPile;
    private int handIndex;
    private char toPile;
    private int pileIndex;
    public CardMoves(char fromPile, int handIndex, char toPile, int pileIndex){
        this.fromPile = fromPile;
        this.handIndex = handIndex;
        this.toPile = toPile;
        this.pileIndex = pileIndex;
    }


    public char getFromPile() {
        return fromPile;
    }

    public int getHandIndex() {
        return handIndex;
    }

    public char getToPile() {
        return toPile;
    }

    public int getPileIndex() {
        return pileIndex;
    }

    @Override
    public boolean endTurn(){
        return false;
    }
}

package Local.Model.Moves;

/**
 * Represents a single card move between piles.
 * Hand and discard pile indices are 1-based; build pile indices are 0-based.
 */
public class CardMoves implements Moves {
    private char fromPile;
    private int fromIndex;
    private char toPile;
    private int toIndex;

    /**
     * Constructs a new CardMoves instance describing a card transfer.
     *
     * @param fromPile  the source pile type (e.g. 'h', 'd', 's')
     * @param fromIndex the index of the source pile
     * @param toPile    the destination pile type (e.g. 'b', 'd')
     * @param toIndex   the index of the destination pile
     */
    public CardMoves(char fromPile, int fromIndex, char toPile, int toIndex){
        this.fromPile = fromPile;
        this.fromIndex = fromIndex;
        this.toPile = toPile;
        this.toIndex = toIndex;
    }


    /**
     * Returns the source pile identifier.
     *
     * @return fromPile, the source pile type
     */
    public char getFromPile() {
        return fromPile;
    }


    /**
     * Returns the source pile index.
     *
     * @return fromIndex, the source pile index
     */
    public int getFromIndex() {
        return fromIndex;
    }


    /**
     * Returns the destination pile identifier.
     *
     * @return toPile, the destination pile type
     */
    public char getToPile() {
        return toPile;
    }


    /**
     * Returns the destination pile index.
     *
     * @return toIndex, the destination pile index
     */
    public int getToIndex() {
        return toIndex;
    }



    /**
     * Indicates whether this move ends the current player's turn.
     *
     * According to the game rules, a move from the hand to a discard pile
     * always ends the turn.
     *
     * @return true if the move ends the turn, false otherwise
     */
    @Override
    public boolean endTurn() {
        return fromPile == 'h' && toPile == 'd';
    }

}

package Local.Model.Moves;

public interface Moves {

    /**
     * Indicates whether this move ends the current player's turn.
     *
     * @return true if the turn should end after this move, false otherwise
     */
    boolean endTurn();
}

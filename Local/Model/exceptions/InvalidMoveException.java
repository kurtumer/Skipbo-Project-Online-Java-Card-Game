package Local.Model.exceptions;

/**
 * Thrown when a move is malformed or references invalid piles or indices.
 */
public class InvalidMoveException extends RuntimeException {
    public InvalidMoveException(String message) {
        super(message);
    }
}

package Local.Model.exceptions;

/**
 * Thrown when a well-formed move violates Skip-Bo rules.
 */
public class IllegalMoveException extends RuntimeException {
    public IllegalMoveException(String message) {
        super(message);
    }
}

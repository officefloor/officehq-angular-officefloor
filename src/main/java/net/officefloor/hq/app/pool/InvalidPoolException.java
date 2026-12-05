package net.officefloor.hq.app.pool;

/** A pool, or a pool member, that is refused: nothing is written. */
public class InvalidPoolException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidPoolException(String message) {
        super(message);
    }
}

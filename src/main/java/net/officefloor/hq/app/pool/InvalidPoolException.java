package net.officefloor.hq.app.pool;

/** A pool or pool member, its sheet or the signed-in user are missing or not allowed. */
public class InvalidPoolException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidPoolException(String message) {
        super(message);
    }
}

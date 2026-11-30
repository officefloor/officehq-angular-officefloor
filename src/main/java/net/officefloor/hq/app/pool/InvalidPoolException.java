package net.officefloor.hq.app.pool;

/** A pool, or a pool member, refused: responds 400 with the message. Nothing is written. */
public class InvalidPoolException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidPoolException(String message) {
        super(message);
    }
}

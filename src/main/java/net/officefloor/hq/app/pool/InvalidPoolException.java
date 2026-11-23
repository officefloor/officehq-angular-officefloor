package net.officefloor.hq.app.pool;

/** A pool, or a member added to one, is not acceptable. */
public class InvalidPoolException extends Exception {

    public InvalidPoolException(String message) {
        super(message);
    }
}

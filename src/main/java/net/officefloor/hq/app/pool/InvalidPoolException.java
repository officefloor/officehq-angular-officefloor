package net.officefloor.hq.app.pool;

/** A pool change that is refused; nothing is written. */
public class InvalidPoolException extends Exception {
    public InvalidPoolException(String message) {
        super(message);
    }
}

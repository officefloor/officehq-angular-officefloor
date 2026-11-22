package net.officefloor.hq.app.pool;

/** A pool or pool member add that is refused (a blank or taken name, a bad share, a person already in the pool). */
public class InvalidPoolException extends Exception {
    public InvalidPoolException(String message) {
        super(message);
    }
}

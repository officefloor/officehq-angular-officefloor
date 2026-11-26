package net.officefloor.hq.app.sheet;

/** The pool, or the member added to it, is refused: a blank or taken name, a bad share or a person already in it. */
public class InvalidPoolException extends Exception {
    public InvalidPoolException(String message) {
        super(message);
    }
}

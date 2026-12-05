package net.officefloor.hq.app.columns;

/** A column choice that cannot be saved. */
public class InvalidColumnsException extends Exception {
    public InvalidColumnsException(String message) {
        super(message);
    }
}

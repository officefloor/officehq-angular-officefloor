package net.officefloor.hq.app.user;

/** A column choice that is refused. */
public class InvalidColumnsException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidColumnsException(String message) {
        super(message);
    }
}

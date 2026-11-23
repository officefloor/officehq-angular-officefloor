package net.officefloor.hq.app.user;

/** A locale choice that is refused: nothing is saved. */
public class InvalidLocaleException extends Exception {

    private static final long serialVersionUID = 1L;

    public InvalidLocaleException(String message) {
        super(message);
    }
}

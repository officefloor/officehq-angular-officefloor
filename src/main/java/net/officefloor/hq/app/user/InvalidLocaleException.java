package net.officefloor.hq.app.user;

/** A locale change that is refused. */
public class InvalidLocaleException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidLocaleException(String message) {
        super(message);
    }
}

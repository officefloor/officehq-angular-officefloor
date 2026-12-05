package net.officefloor.hq.app.locale;

/** A locale that is not one of the choices. */
public class InvalidLocaleException extends Exception {
    public InvalidLocaleException(String message) {
        super(message);
    }
}

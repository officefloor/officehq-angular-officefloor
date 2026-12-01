package net.officefloor.hq.app.locale;

/** The locale given is not one a user may choose. */
public class InvalidLocaleException extends Exception {
    public InvalidLocaleException(String value) {
        super("'" + value + "' is not a locale (en or de).");
    }
}

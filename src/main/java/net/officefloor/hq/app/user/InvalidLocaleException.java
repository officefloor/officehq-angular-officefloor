package net.officefloor.hq.app.user;

/** The locale is not one the screen offers, or no user is signed in. */
public class InvalidLocaleException extends Exception {
    public InvalidLocaleException(String message) {
        super(message);
    }
}

package net.officefloor.hq.app.sheet;

/** A sheet's today was given that is not a real date. */
public class InvalidTodayException extends Exception {
    public InvalidTodayException(String message) {
        super(message);
    }
}

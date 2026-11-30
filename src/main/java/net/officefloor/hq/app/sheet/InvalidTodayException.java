package net.officefloor.hq.app.sheet;

/** The date given for a sheet's today is not a real yyyy-mm-dd date. */
public class InvalidTodayException extends Exception {
    public InvalidTodayException(String value) {
        super("'" + value + "' is not a date (yyyy-mm-dd).");
    }
}

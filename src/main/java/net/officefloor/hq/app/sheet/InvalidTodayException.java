package net.officefloor.hq.app.sheet;

/** The date given for a sheet's today is missing or not a real calendar date. */
public class InvalidTodayException extends Exception {

    public InvalidTodayException(String message) {
        super(message);
    }
}

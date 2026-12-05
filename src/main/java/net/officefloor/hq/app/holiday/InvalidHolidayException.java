package net.officefloor.hq.app.holiday;

/** A holiday whose date is not a date, or is already on the sheet's list. */
public class InvalidHolidayException extends Exception {
    public InvalidHolidayException(String message) {
        super(message);
    }
}

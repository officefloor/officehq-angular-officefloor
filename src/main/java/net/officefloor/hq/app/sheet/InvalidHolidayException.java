package net.officefloor.hq.app.sheet;

/** The holiday given has a bad date or is already on the sheet's list. */
public class InvalidHolidayException extends Exception {
    public InvalidHolidayException(String message) {
        super(message);
    }
}

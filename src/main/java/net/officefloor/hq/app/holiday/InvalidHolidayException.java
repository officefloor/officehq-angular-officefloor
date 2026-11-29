package net.officefloor.hq.app.holiday;

/** A holiday's date, its sheet or the signed-in user are missing or not allowed. */
public class InvalidHolidayException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidHolidayException(String message) {
        super(message);
    }
}

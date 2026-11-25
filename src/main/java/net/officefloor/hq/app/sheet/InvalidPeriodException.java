package net.officefloor.hq.app.sheet;

/** The period given has no name, a name in use, bad dates, or overlaps another period of the sheet. */
public class InvalidPeriodException extends Exception {
    public InvalidPeriodException(String message) {
        super(message);
    }
}

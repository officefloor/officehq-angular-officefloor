package net.officefloor.hq.app.period;

/** The period has no name, a name already on the sheet, bad dates, or overlaps another period. */
public class InvalidPeriodException extends Exception {
    public InvalidPeriodException(String message) {
        super(message);
    }
}

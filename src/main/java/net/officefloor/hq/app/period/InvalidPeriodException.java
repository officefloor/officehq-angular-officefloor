package net.officefloor.hq.app.period;

/** A period that is refused (no sheet, a missing or taken name, bad dates, or overlapping another). */
public class InvalidPeriodException extends Exception {
    public InvalidPeriodException(String message) {
        super(message);
    }
}

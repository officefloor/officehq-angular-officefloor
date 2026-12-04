package net.officefloor.hq.app.period;

/** A period without a name, with a bad date, ending before it starts, named as another or overlapping another. */
public class InvalidPeriodException extends Exception {
    public InvalidPeriodException(String message) {
        super(message);
    }
}

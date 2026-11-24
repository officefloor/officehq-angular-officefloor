package net.officefloor.hq.app.period;

/** A period add that is refused; nothing is written. */
public class InvalidPeriodException extends Exception {
    public InvalidPeriodException(String message) {
        super(message);
    }
}

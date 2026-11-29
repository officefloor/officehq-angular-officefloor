package net.officefloor.hq.app.period;

/** A period's values, its sheet or the signed-in user are missing or not allowed. */
public class InvalidPeriodException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidPeriodException(String message) {
        super(message);
    }
}

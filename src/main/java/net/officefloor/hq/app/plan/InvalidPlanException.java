package net.officefloor.hq.app.plan;

/** A plan was given with a bad amount, date or interval, or an end before its start. */
public class InvalidPlanException extends Exception {
    public InvalidPlanException(String message) {
        super(message);
    }
}

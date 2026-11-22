package net.officefloor.hq.app.plan;

/** A plan add or a generate that is refused (a bad amount, interval or date; an end before the start). */
public class InvalidPlanException extends Exception {
    public InvalidPlanException(String message) {
        super(message);
    }
}

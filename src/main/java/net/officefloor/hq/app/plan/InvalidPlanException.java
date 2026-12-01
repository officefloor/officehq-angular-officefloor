package net.officefloor.hq.app.plan;

/** A plan's amount, dates or interval are refused. */
public class InvalidPlanException extends Exception {
    public InvalidPlanException(String message) {
        super(message);
    }
}

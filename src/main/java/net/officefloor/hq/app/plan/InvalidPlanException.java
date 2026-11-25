package net.officefloor.hq.app.plan;

/** A plan add or a generate that is refused; nothing is written. */
public class InvalidPlanException extends Exception {
    public InvalidPlanException(String message) {
        super(message);
    }
}

package net.officefloor.hq.app.plan;

/** A plan's values, its sheet or the signed-in user are missing or not allowed. */
public class InvalidPlanException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidPlanException(String message) {
        super(message);
    }
}

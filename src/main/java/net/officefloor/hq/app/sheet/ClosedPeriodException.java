package net.officefloor.hq.app.sheet;

/** The claim asked to change is dated (or would be dated) inside a closed period. */
public class ClosedPeriodException extends Exception {
    public ClosedPeriodException(String period) {
        super("Period " + period + " is closed: its claims cannot be changed");
    }
}

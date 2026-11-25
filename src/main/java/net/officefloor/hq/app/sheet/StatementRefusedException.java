package net.officefloor.hq.app.sheet;

/** A statement cannot be taken (its as-of date is after the sheet's today or before the person was added) or
 *  cancelled (the user is not a steward, or the person has no statement). */
public class StatementRefusedException extends Exception {
    public StatementRefusedException(String message) {
        super(message);
    }
}

package net.officefloor.hq.app.sheet;

/** A clone of the sheet that is not allowed: no other id, not a steward, or the other sheet already used. */
public class CloneRefusedException extends Exception {
    public CloneRefusedException(String message) {
        super(message);
    }
}

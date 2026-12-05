package net.officefloor.hq.app.claim;

/** A claim another user's open editor locks. */
public class ClaimLockedException extends Exception {
    public ClaimLockedException(String message) {
        super(message);
    }
}

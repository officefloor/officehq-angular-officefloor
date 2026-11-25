package net.officefloor.hq.app.sheet;

/** The status change asked of a claim is unknown or not allowed from the claim's current status. */
public class InvalidClaimStatusException extends Exception {
    private final boolean conflict;

    public InvalidClaimStatusException(String message, boolean conflict) {
        super(message);
        this.conflict = conflict;
    }

    /** True when the status is known but the claim's current status does not allow the change. */
    public boolean isConflict() {
        return conflict;
    }
}

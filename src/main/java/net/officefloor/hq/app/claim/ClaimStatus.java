package net.officefloor.hq.app.claim;

/**
 * Where a claim is: DRAFT, then OPEN, then SETTLED; a clerk's settling above the clerk limit makes it PENDING
 * instead, which a steward approves (SETTLED) or rejects (back to OPEN); a DRAFT, OPEN or PENDING claim may be VOID.
 */
public enum ClaimStatus {
    DRAFT, OPEN, PENDING, SETTLED, VOID;

    /** Whether a claim in this status may move to the next one by opening, settling or voiding it. */
    public boolean canBecome(ClaimStatus next) {
        return switch (next) {
            case OPEN -> this == DRAFT;
            case SETTLED, PENDING -> this == OPEN;
            case VOID -> this == DRAFT || this == OPEN || this == PENDING;
            case DRAFT -> false;
        };
    }

    /** Whether a claim in this status is open: OPEN, or PENDING (awaiting a steward's approval). */
    public boolean isOpen() {
        return this == OPEN || this == PENDING;
    }
}

package net.officefloor.hq.app.claim;

/**
 * Where a claim is: DRAFT, then OPEN, then SETTLED; a clerk's settling above the clerk limit makes it PENDING
 * instead, which a steward approves (SETTLED) or rejects (back to OPEN); a DRAFT, OPEN or PENDING claim may be VOID.
 * Opening a DRAFT whose due is above the sheet's review threshold in force on its date makes it REVIEW instead,
 * which a steward's review makes OPEN; a REVIEW claim may be VOID too.
 * A DRAFT may be DELETED (it then counts nowhere); on the sheet-today it was deleted it may be restored to DRAFT.
 */
public enum ClaimStatus {
    DRAFT, OPEN, PENDING, SETTLED, VOID, DELETED, REVIEW;

    /** Whether a claim in this status may move to the next one by opening, settling or voiding it. */
    public boolean canBecome(ClaimStatus next) {
        return switch (next) {
            case OPEN -> this == DRAFT;
            case REVIEW -> this == DRAFT;
            case SETTLED, PENDING -> this == OPEN;
            case VOID -> this == DRAFT || this == OPEN || this == PENDING || this == REVIEW;
            case DELETED -> this == DRAFT;
            case DRAFT -> false; // a DELETED claim is restored by RestoreClaim, on the day it was deleted only
        };
    }

    /** Whether a claim in this status is open: OPEN, or PENDING (awaiting a steward's approval). */
    public boolean isOpen() {
        return this == OPEN || this == PENDING;
    }
}

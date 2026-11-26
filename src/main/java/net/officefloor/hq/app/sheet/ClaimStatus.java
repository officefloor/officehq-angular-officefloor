package net.officefloor.hq.app.sheet;

import java.util.Set;

/**
 * A claim's status. A claim starts as DRAFT; DRAFT can be opened, OPEN settled (by a clerk above the clerk limit it
 * goes to PENDING instead), PENDING approved (to SETTLED) or rejected (back to OPEN), and DRAFT, OPEN or PENDING
 * voided; a steward may also void a SETTLED claim within 7 days of its settlement. VOID is final. A DRAFT can be deleted (DELETED, counting nowhere) and restored to DRAFT on the sheet-today it was deleted. A DRAFT whose due is above the review threshold goes to REVIEW when
 * opened (counting nowhere) until a steward reviews it (to OPEN); a REVIEW claim can be voided. Only OPEN,
 * PENDING and SETTLED claims count toward the totals.
 */
public enum ClaimStatus {
    DRAFT, OPEN, PENDING, SETTLED, VOID, DELETED, REVIEW;

    /** The statuses a claim may be in to move to this one. */
    public Set<ClaimStatus> allowedFrom() {
        return switch (this) {
            case OPEN -> Set.of(DRAFT, PENDING, REVIEW);
            case PENDING -> Set.of(OPEN);
            case SETTLED -> Set.of(OPEN, PENDING);
            case VOID -> Set.of(DRAFT, OPEN, PENDING, REVIEW);
            case DELETED -> Set.of(DRAFT);
            case DRAFT -> Set.of(DELETED);
            case REVIEW -> Set.of(DRAFT);
        };
    }

    /** Whether a claim in this status counts toward claimed, due-total and the sheet's totals. */
    public boolean counts() {
        return this == OPEN || this == PENDING || this == SETTLED;
    }

    /** Whether a claim in this status is still open: OPEN or PENDING (it goes overdue, a hold takes it out). */
    public boolean live() {
        return this == OPEN || this == PENDING;
    }
}

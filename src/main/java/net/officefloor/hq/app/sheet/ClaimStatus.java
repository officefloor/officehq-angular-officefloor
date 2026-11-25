package net.officefloor.hq.app.sheet;

import java.util.Set;

/**
 * A claim's status. A claim starts as DRAFT; DRAFT can be opened, OPEN settled, and DRAFT or OPEN
 * voided. SETTLED and VOID are final. Only OPEN and SETTLED claims count toward the totals.
 */
public enum ClaimStatus {
    DRAFT, OPEN, SETTLED, VOID;

    /** The statuses a claim may be in to move to this one. */
    public Set<ClaimStatus> allowedFrom() {
        return switch (this) {
            case OPEN -> Set.of(DRAFT);
            case SETTLED -> Set.of(OPEN);
            case VOID -> Set.of(DRAFT, OPEN);
            case DRAFT -> Set.of();
        };
    }

    /** Whether a claim in this status counts toward claimed, due-total and the sheet's totals. */
    public boolean counts() {
        return this == OPEN || this == SETTLED;
    }
}

package net.officefloor.hq.app.claim;

import java.util.Set;

/** A change of a claim's status: the statuses it may be taken from, the status it gives and the
 *  audit event it records. (A clerk's SETTLE above the clerk limit gives PENDING instead, recorded
 *  as CLAIM_PENDING.) */
public enum ClaimAction {
    OPEN(Set.of(ClaimStatus.DRAFT), ClaimStatus.OPEN, "CLAIM_OPENED"),
    SETTLE(Set.of(ClaimStatus.OPEN), ClaimStatus.SETTLED, "CLAIM_SETTLED"),
    APPROVE(Set.of(ClaimStatus.PENDING), ClaimStatus.SETTLED, "CLAIM_APPROVED"),
    REJECT(Set.of(ClaimStatus.PENDING), ClaimStatus.OPEN, "CLAIM_REJECTED"),
    VOID(Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN, ClaimStatus.PENDING, ClaimStatus.SETTLED, ClaimStatus.REVIEW), ClaimStatus.VOID, "CLAIM_VOIDED"),
    /** A steward's review of a REVIEW claim: it becomes OPEN and is numbered later, at settlement (CLAIM_REVIEWED, then CLAIM_OPENED). */
    REVIEW(Set.of(ClaimStatus.REVIEW), ClaimStatus.OPEN, "CLAIM_REVIEWED"),
    DELETE(Set.of(ClaimStatus.DRAFT), ClaimStatus.DELETED, "CLAIM_DELETED"),
    RESTORE(Set.of(ClaimStatus.DELETED), ClaimStatus.DRAFT, "CLAIM_RESTORED");

    /** The event recorded when a clerk's settle leaves the claim PENDING. */
    public static final String PENDING_EVENT = "CLAIM_PENDING";

    /** The event recorded when an open leaves the claim REVIEW (its due is above the review threshold). */
    public static final String REVIEW_EVENT = "CLAIM_REVIEW";

    private final Set<ClaimStatus> from;
    private final ClaimStatus to;
    private final String event;

    ClaimAction(Set<ClaimStatus> from, ClaimStatus to, String event) {
        this.from = from;
        this.to = to;
        this.event = event;
    }

    public boolean allowedFrom(ClaimStatus status) {
        return from.contains(status);
    }

    public ClaimStatus to() {
        return to;
    }

    public String event() {
        return event;
    }
}

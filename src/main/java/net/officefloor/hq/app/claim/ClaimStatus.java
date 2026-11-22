package net.officefloor.hq.app.claim;

import java.util.Set;

/** A claim's status. A DELETED claim counts nowhere, nor does a claim in REVIEW (opened above the review threshold, awaiting a steward). Only OPEN, PENDING and SETTLED claims count toward claimed and due totals. */
public enum ClaimStatus {
    DRAFT, OPEN, PENDING, SETTLED, VOID, DELETED, REVIEW;

    /** Whether the claim is open: OPEN, or PENDING a steward's approval (handled like OPEN, but not bound by a statement). */
    public boolean isOpen() {
        return this == OPEN || this == PENDING;
    }

    /** A change of status: the statuses it may be taken from, the status it leads to and its audit event. */
    public enum Action {
        OPEN(Set.of(ClaimStatus.DRAFT), ClaimStatus.OPEN, "CLAIM_OPENED"),
        SETTLE(Set.of(ClaimStatus.OPEN), ClaimStatus.SETTLED, "CLAIM_SETTLED"),
        VOID(Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN, ClaimStatus.PENDING, ClaimStatus.SETTLED, ClaimStatus.REVIEW), ClaimStatus.VOID, "CLAIM_VOIDED"),
        APPROVE(Set.of(ClaimStatus.PENDING), ClaimStatus.SETTLED, "CLAIM_APPROVED"),
        REJECT(Set.of(ClaimStatus.PENDING), ClaimStatus.OPEN, "CLAIM_REJECTED"),
        DELETE(Set.of(ClaimStatus.DRAFT), ClaimStatus.DELETED, "CLAIM_DELETED"),
        RESTORE(Set.of(ClaimStatus.DELETED), ClaimStatus.DRAFT, "CLAIM_RESTORED"),
        /** A steward's review of a REVIEW claim: it is opened (CLAIM_REVIEWED, then CLAIM_OPENED with its number). */
        REVIEW(Set.of(ClaimStatus.REVIEW), ClaimStatus.OPEN, "CLAIM_REVIEWED");

        private final Set<ClaimStatus> from;
        private final ClaimStatus to;
        private final String event;

        Action(Set<ClaimStatus> from, ClaimStatus to, String event) {
            this.from = from;
            this.to = to;
            this.event = event;
        }

        public Set<ClaimStatus> from() {
            return from;
        }

        public ClaimStatus to() {
            return to;
        }

        public String event() {
            return event;
        }
    }
}

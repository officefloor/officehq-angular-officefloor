package net.officefloor.hq.app.claim;

import java.util.Set;

/** A claim's status. Only OPEN and SETTLED claims count toward claimed and due totals. */
public enum ClaimStatus {
    DRAFT, OPEN, SETTLED, VOID;

    /** A change of status: the statuses it may be taken from, the status it leads to and its audit event. */
    public enum Action {
        OPEN(Set.of(ClaimStatus.DRAFT), ClaimStatus.OPEN, "CLAIM_OPENED"),
        SETTLE(Set.of(ClaimStatus.OPEN), ClaimStatus.SETTLED, "CLAIM_SETTLED"),
        VOID(Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN), ClaimStatus.VOID, "CLAIM_VOIDED");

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

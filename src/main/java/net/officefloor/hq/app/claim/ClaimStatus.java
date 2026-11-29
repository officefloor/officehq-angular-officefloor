package net.officefloor.hq.app.claim;

/** Where a claim is in its life. Only OPEN and SETTLED claims count toward claimed and due. */
public enum ClaimStatus {
    DRAFT, OPEN, SETTLED, VOID;

    /** A status change asked for on the screen: the status it leads to, its audit event and from where. */
    public enum Action {
        OPEN(ClaimStatus.OPEN, "CLAIM_OPENED", "Only a draft claim can be opened."),
        SETTLE(ClaimStatus.SETTLED, "CLAIM_SETTLED", "Only an open claim can be settled."),
        VOID(ClaimStatus.VOID, "CLAIM_VOIDED", "Only a draft or open claim can be voided.");

        final ClaimStatus to;
        final String event;
        final String refusal;

        Action(ClaimStatus to, String event, String refusal) {
            this.to = to;
            this.event = event;
            this.refusal = refusal;
        }

        boolean allowedFrom(ClaimStatus from) {
            return switch (this) {
                case OPEN -> from == DRAFT;
                case SETTLE -> from == ClaimStatus.OPEN;
                case VOID -> from == DRAFT || from == ClaimStatus.OPEN;
            };
        }
    }
}

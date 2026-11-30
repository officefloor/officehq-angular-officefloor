package net.officefloor.hq.app.claim;

/**
 * Where a claim is in its life. Only OPEN, PENDING and SETTLED claims count toward claimed and due. A
 * PENDING claim is one a clerk settled above the clerk limit: it waits for a steward to approve it
 * (SETTLED) or reject it (back to OPEN), and is otherwise handled like an OPEN one. A DELETED claim is a
 * deleted draft: it counts nowhere and can only be restored (back to DRAFT) on the sheet's today it was deleted.
 */
public enum ClaimStatus {
    DRAFT, OPEN, PENDING, SETTLED, VOID, DELETED,
    /** Opened with a due above the review threshold: unnumbered (a claim is numbered when settled), counts nowhere, until a steward reviews it (OPEN). */
    REVIEW;

    /** Whether the claim is open or waiting on a steward: both are live, go overdue and are held. */
    public boolean isOpen() {
        return this == OPEN || this == PENDING;
    }

    /** A status change asked for on the screen: the status it leads to, its audit event and from where. */
    public enum Action {
        OPEN(ClaimStatus.OPEN, "CLAIM_OPENED", "Only a draft claim can be opened."),
        SETTLE(ClaimStatus.SETTLED, "CLAIM_SETTLED", "Only an open claim can be settled."),
        VOID(ClaimStatus.VOID, "CLAIM_VOIDED", "Only a draft, open, pending, review or settled claim can be voided."),
        APPROVE(ClaimStatus.SETTLED, "CLAIM_APPROVED", "Only a pending claim can be approved."),
        REJECT(ClaimStatus.OPEN, "CLAIM_REJECTED", "Only a pending claim can be rejected."),
        RESETTLE(ClaimStatus.SETTLED, "CLAIM_RESETTLED", "Only a settled claim can be re-settled."),
        DELETE(ClaimStatus.DELETED, "CLAIM_DELETED", "Only a draft claim can be deleted."),
        RESTORE(ClaimStatus.DRAFT, "CLAIM_RESTORED", "Only a deleted claim can be restored."),
        REVIEW(ClaimStatus.OPEN, "CLAIM_REVIEWED", "Only a claim in review can be reviewed.");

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
                case VOID -> from == DRAFT || from.isOpen() || from == ClaimStatus.SETTLED || from == ClaimStatus.REVIEW;
                case APPROVE, REJECT -> from == PENDING;
                case RESETTLE -> from == ClaimStatus.SETTLED;
                case DELETE -> from == DRAFT;
                case RESTORE -> from == DELETED;
                case REVIEW -> from == ClaimStatus.REVIEW;
            };
        }
    }
}

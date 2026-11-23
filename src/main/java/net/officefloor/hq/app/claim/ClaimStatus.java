package net.officefloor.hq.app.claim;

/** A claim's status. A claim starts DRAFT; it can be opened, then settled; a clerk settling it above
 *  the clerk limit makes it PENDING, which a steward approves (SETTLED) or rejects (back to OPEN). A
 *  DRAFT, OPEN or PENDING claim can be voided; a steward may void a SETTLED claim within 7 days of its
 *  settlement (see {@link Claim#settledOn()}). VOID is final. Only OPEN, PENDING and
 *  SETTLED claims count toward totals. */
public enum ClaimStatus {
    DRAFT, OPEN, PENDING, SETTLED, VOID,
    /** Opened with a due above the sheet's review threshold in force on its date: awaits a steward's
     *  review (then OPEN, numbered); counts in no total, cannot be edited, settled or split; can be voided. */
    REVIEW,
    /** A deleted DRAFT: counts nowhere; restorable (to DRAFT) on the sheet-today it was deleted. */
    DELETED;

    public boolean counts() {
        return this == OPEN || this == PENDING || this == SETTLED;
    }

    /** Whether the claim is still open: OPEN or PENDING (it goes overdue, a hold takes it out of totals). */
    public boolean isOpen() {
        return this == OPEN || this == PENDING;
    }

    /** Whether a claim of this status counts when it is {@code held} (a hold covers it and no statement binds it: open claims then do not). */
    public boolean countsFor(boolean held) {
        return held ? this == SETTLED : counts();
    }
}

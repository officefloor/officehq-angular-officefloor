package net.officefloor.hq.app.claim;

/** A claim's status. A claim starts DRAFT; it can be opened, then settled; a DRAFT or OPEN claim can
 *  be voided. SETTLED and VOID are final. Only OPEN and SETTLED claims count toward totals. */
public enum ClaimStatus {
    DRAFT, OPEN, SETTLED, VOID;

    public boolean counts() {
        return this == OPEN || this == SETTLED;
    }

    /** Whether a claim of this status counts when its person is {@code held} (OPEN claims then do not). */
    public boolean countsFor(boolean held) {
        return held ? this == SETTLED : counts();
    }
}

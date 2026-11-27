package net.officefloor.hq.app.claim;

/**
 * A claim as the screen reads it: the amount with two decimals, the date as yyyy-mm-dd, and its
 * status (DRAFT, OPEN, SETTLED or VOID), and its number (given when opened and kept when voided;
 * null for a draft or a claim voided as a draft), and its due fixed when it was settled (two decimals; null while it is not settled, or
 * when it was settled with no rate, so the screen works it out from the rate in force), and who opened
 * it (null until opened), and whether its figure is bound by its person's last statement, with that
 * bound figure (two decimals; null when it was n/a then or it is not bound).
 */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status, Long number,
        String settledDue, String openedBy, boolean stated, String statedDue) {

    /** A claim no statement has bound. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, Long number,
            String settledDue, String openedBy) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, false, null);
    }
}

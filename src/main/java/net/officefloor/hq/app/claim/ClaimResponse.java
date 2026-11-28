package net.officefloor.hq.app.claim;

/**
 * A claim as the screen reads it: the amount with two decimals, the date as yyyy-mm-dd, and its
 * status (DRAFT, OPEN, PENDING, SETTLED or VOID), and its number (given when opened and kept when voided;
 * null for a draft or a claim voided as a draft), and its due fixed when it was settled (two decimals; null while it is not settled, or
 * when it was settled with no rate, so the screen works it out from the rate in force), and who opened
 * it (null until opened), and whether its figure is bound by its person's last statement, with that
 * bound figure (two decimals; null when it was n/a then or it is not bound), and, for a correction (a
 * negative amount), the number of the SETTLED claim of the same person it corrects (null otherwise), and
 * its due-by (yyyy-mm-dd), fixed when it was created from the terms of its person's grade then.
 */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
        String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy) {

    /** A claim whose due-by is not known here. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, null);
    }

    /** A claim that corrects nothing. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, null);
    }

    /** A claim no statement has bound, correcting the claim numbered {@code corrects} (null: none). */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, String corrects) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, false, null, corrects);
    }

    /** Whether it is a correction: it names the settled claim it corrects (its amount is negative). */
    public boolean isCorrection() {
        return corrects != null;
    }
}

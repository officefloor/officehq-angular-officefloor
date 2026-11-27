package net.officefloor.hq.app.claim;

/**
 * A claim as the screen reads it: the amount with two decimals, the date as yyyy-mm-dd, and its
 * status (DRAFT, OPEN, SETTLED or VOID), and its number (given when opened; null for a draft or a
 * voided claim), and its due fixed when it was settled (two decimals; null while it is not settled, or
 * when it was settled with no rate, so the screen works it out from the rate in force), and who opened
 * it (null until opened).
 */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status, Long number,
        String settledDue, String openedBy) {
}

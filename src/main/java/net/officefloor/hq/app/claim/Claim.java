package net.officefloor.hq.app.claim;

/**
 * A claim as the screen sees it: its amount with two decimals, its date (yyyy-mm-dd), note and status
 * (DRAFT, OPEN, SETTLED or VOID) and number (given when opened; null for a draft or a voided claim), and
 * due: the figure fixed when it was settled (two decimals), null while its due is live (not settled, or
 * settled while its grade had no rate), and openedBy: the user who opened it (null if never opened).
 */
public record Claim(long id, long personId, String amount, String date, String note, String status,
        Long number, String due, String openedBy) {
}

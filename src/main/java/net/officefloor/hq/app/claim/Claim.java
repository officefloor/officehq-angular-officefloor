package net.officefloor.hq.app.claim;

/**
 * A claim as the screen sees it: its amount with two decimals, its date (yyyy-mm-dd), note and status
 * (DRAFT, OPEN, SETTLED or VOID).
 */
public record Claim(long id, long personId, String amount, String date, String note, String status) {
}

package net.officefloor.hq.app.claim;

/**
 * A claim as the screen reads it: the amount with two decimals, the date as yyyy-mm-dd, and its
 * status (DRAFT, OPEN, SETTLED or VOID).
 */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status) {
}

package net.officefloor.hq.app.claim;

/**
 * A claim as the screen reads it: the amount with two decimals, the date as yyyy-mm-dd, and its
 * status (DRAFT, OPEN, SETTLED or VOID), and its number (given when opened; null for a draft or a
 * voided claim).
 */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status, Long number) {
}

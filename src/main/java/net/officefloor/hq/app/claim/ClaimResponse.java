package net.officefloor.hq.app.claim;

/** A claim as the screen reads it: the amount with two decimals, the date as yyyy-mm-dd. */
public record ClaimResponse(long id, long personId, String amount, String date, String note) {
}

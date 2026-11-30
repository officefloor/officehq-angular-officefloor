package net.officefloor.hq.app.claim;

/** A claim as the screen shows it: amount with two decimals, date as yyyy-mm-dd. */
public record ClaimResponse(long id, long personId, String amount, String date, String note) {
}

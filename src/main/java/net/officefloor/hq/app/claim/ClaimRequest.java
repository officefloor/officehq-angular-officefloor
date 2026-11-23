package net.officefloor.hq.app.claim;

/** Body of an add or edit of a claim: an amount, a date (yyyy-MM-dd; blank for the sheet's today)
 *  and a note (may be empty). */
public record ClaimRequest(String amount, String date, String note) {
}

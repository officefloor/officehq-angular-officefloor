package net.officefloor.hq.app.claim;

/** The body of an add or edit of a claim: amount, date (blank = sheet's today), note and user. */
public record ClaimRequest(String amount, String date, String note, String user) {
}

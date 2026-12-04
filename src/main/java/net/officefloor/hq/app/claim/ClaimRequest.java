package net.officefloor.hq.app.claim;

/** The body of an add or an edit of a claim; a blank date takes the sheet's today. */
public record ClaimRequest(String amount, String date, String note) {
}

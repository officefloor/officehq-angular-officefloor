package net.officefloor.hq.app.sheet;

/** The body of an add or edit of a claim: an amount (required), a date (blank = sheet's today), a note. */
public record ClaimRequest(String amount, String date, String note) {
}

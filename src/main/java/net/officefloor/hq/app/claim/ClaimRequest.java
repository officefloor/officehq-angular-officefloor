package net.officefloor.hq.app.claim;

/** Body of an add or edit of a claim: amount (required), date (blank = sheet's today), note. */
public record ClaimRequest(String amount, String date, String note) {
}

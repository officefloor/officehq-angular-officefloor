package net.officefloor.hq.app.claim;

/** Body of an add or edit of a claim: an amount, a date (yyyy-MM-dd; blank for the sheet's today)
 *  a note (may be empty) and, for a correction (a negative amount), the number of the SETTLED claim of
 *  the same person it corrects (blank for none), and an external reference (blank for none), and its tags
 *  (comma separated; blank for none). */
public record ClaimRequest(String amount, String date, String note, String corrects, String ref, String tags) {
}

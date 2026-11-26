package net.officefloor.hq.app.sheet;

/** Body of an add or edit of a claim: amount, date (yyyy-MM-dd; blank for the sheet's today) note and corrects (the
 * number of the SETTLED claim a negative amount corrects; blank for none) and ref (an external reference; blank for none) and tags (comma separated; blank for none). */
public record ClaimRequest(String amount, String date, String note, String corrects, String ref, String tags) {
}

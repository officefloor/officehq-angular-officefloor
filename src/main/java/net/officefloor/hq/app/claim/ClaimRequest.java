package net.officefloor.hq.app.claim;

/** The body of an add or edit of a claim: amount, date (blank = sheet's today), note, user, and the
 *  number of the settled claim a correction (a negative amount) corrects (blank when none), and its external reference (blank when none), and its tags: comma separated (blank when none). */
public record ClaimRequest(String amount, String date, String note, String user, String corrects, String ref, String tags) {
}

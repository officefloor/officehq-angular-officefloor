package net.officefloor.hq.app.sheet;

/**
 * The body of an add or edit of a claim: an amount (required), a date (blank = sheet's today), a note, and
 * an external reference (blank = none), its tags (comma separated; null = not given), and for a correction (a negative amount) the number of the settled claim of the same person it corrects.
 */
public record ClaimRequest(String amount, String date, String note, String corrects, String ref,
        String tags) {
}

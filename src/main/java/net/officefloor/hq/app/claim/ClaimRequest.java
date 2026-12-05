package net.officefloor.hq.app.claim;

/**
 * The body of an add or an edit of a claim; a blank date takes the sheet's today. A negative amount is a
 * correction and must name, by number, the claim it corrects. Tags are comma separated.
 */
public record ClaimRequest(String amount, String date, String note, String corrects, String ref, String tags) {
}

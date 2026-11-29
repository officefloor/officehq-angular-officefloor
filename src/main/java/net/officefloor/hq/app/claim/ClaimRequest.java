package net.officefloor.hq.app.claim;

/** Body of an add or edit of a claim: the signed-in user and the claim's values as typed; corrects is the number of the settled claim a correction corrects (blank for none); ref is the external reference (blank for none); tags is the comma separated tags as typed (blank for none). */
public record ClaimRequest(String user, String amount, String date, String note, String corrects, String ref, String tags) {
}

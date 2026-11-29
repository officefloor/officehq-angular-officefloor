package net.officefloor.hq.app.claim;

/** Body of an add or edit of a claim: the signed-in user and the claim's values as typed. */
public record ClaimRequest(String user, String amount, String date, String note) {
}

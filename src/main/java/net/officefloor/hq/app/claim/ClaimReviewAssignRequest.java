package net.officefloor.hq.app.claim;

/** Who assigns a claim's review, and the user it is assigned to. */
public record ClaimReviewAssignRequest(String by, String user) {
}

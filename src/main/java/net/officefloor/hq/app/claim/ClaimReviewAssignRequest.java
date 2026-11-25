package net.officefloor.hq.app.claim;

/** The body of a review assignment: the signed-in user, and the user the review is assigned to. */
public record ClaimReviewAssignRequest(String user, String assignee) {
}

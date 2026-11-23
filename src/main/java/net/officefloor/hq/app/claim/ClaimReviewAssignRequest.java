package net.officefloor.hq.app.claim;

/** Request body to assign a REVIEW claim for review: who is acting, and the user it is assigned to. */
public record ClaimReviewAssignRequest(String user, String assignee) {
}

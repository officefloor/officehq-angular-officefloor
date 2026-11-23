package net.officefloor.hq.app.claim;

/** A validated assignment of a claim for review: the acting steward and the (trimmed, non-blank) assignee. */
public record ClaimReviewAssignChange(String sheetId, String user, String assignee) {
}

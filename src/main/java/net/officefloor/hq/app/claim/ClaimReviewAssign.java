package net.officefloor.hq.app.claim;

/** A validated review assignment: the user asking for it, and the user assigned (trimmed; blank when none was given). */
public record ClaimReviewAssign(String user, String assignee) {
}

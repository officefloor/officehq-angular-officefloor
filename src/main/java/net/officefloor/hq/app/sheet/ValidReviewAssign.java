package net.officefloor.hq.app.sheet;

/** A validated review assignment: the user (trimmed, never blank) the claim is assigned to. */
public record ValidReviewAssign(String user) {
}

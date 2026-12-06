package net.officefloor.hq.app.claim;

/** A review assignment read from the body: the user (trimmed, not blank) to assign the review to. */
public record ValidReviewAssign(String user) {
}

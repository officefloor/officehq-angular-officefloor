package net.officefloor.hq.app.claim;

/** Who comments on a claim, and the comment's text. */
public record ClaimCommentRequest(String by, String text) {
}

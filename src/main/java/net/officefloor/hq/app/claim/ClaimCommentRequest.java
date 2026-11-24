package net.officefloor.hq.app.claim;

/** The body of commenting a claim: the user and the comment's text. */
public record ClaimCommentRequest(String user, String text) {
}

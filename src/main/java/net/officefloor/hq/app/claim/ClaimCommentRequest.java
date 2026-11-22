package net.officefloor.hq.app.claim;

/** Request body to comment a claim: who is acting, and the comment's text. */
public record ClaimCommentRequest(String user, String text) {
}

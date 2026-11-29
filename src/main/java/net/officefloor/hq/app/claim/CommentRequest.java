package net.officefloor.hq.app.claim;

/** Body of adding a comment to a claim: the signed-in user and the comment's text. */
public record CommentRequest(String user, String text) {
}

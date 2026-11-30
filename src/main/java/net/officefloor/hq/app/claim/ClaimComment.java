package net.officefloor.hq.app.claim;

/** A validated comment: the user writing it and its trimmed, non-empty text. */
public record ClaimComment(String user, String text) {
}

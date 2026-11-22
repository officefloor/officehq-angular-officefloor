package net.officefloor.hq.app.claim;

/** A validated comment on a claim: its text trimmed and not empty. */
public record ClaimCommentChange(String sheetId, String user, String text) {
}

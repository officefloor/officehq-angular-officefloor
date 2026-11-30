package net.officefloor.hq.app.claim;

/** A checked assignment of a claim's review: on a loaded sheet, by a signed-in user, to a named user. */
public record ValidReviewAssign(String sheetId, String user, String assignee) {
}

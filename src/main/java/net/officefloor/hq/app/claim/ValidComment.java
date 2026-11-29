package net.officefloor.hq.app.claim;

/** A checked comment to add to a claim: its text trimmed and not empty. */
public record ValidComment(String sheetId, String user, String text) {
}

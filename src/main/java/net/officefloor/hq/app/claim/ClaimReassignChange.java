package net.officefloor.hq.app.claim;

/** A validated move of a claim to another person on the sheet. */
public record ClaimReassignChange(String sheetId, String user, long personId) {
}

package net.officefloor.hq.app.claim;

/** A validated lock or release of a claim's editor. */
public record ClaimLockChange(String sheetId, String user) {
}

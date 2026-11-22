package net.officefloor.hq.app.claim;

/** A validated change of a claim's status. */
public record ClaimStatusChange(String sheetId, String user, ClaimStatus.Action action) {
}

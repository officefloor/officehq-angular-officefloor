package net.officefloor.hq.app.claim;

/** A validated hold or release of a claim. */
public record ClaimHoldChange(String sheetId, String user) {
}

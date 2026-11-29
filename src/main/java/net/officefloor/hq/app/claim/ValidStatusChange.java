package net.officefloor.hq.app.claim;

/** A checked status change of a claim. */
public record ValidStatusChange(String sheetId, String user, ClaimStatus.Action action) {
}

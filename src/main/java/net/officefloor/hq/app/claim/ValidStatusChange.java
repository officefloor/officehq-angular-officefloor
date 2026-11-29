package net.officefloor.hq.app.claim;

/** A checked status change of a claim; the reason is the rejection's (null for any other action). */
public record ValidStatusChange(String sheetId, String user, ClaimStatus.Action action, String reason) {
}

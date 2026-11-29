package net.officefloor.hq.app.claim;

/** A checked status change of a claim; the reason is the rejection's, or the void reason chosen
 * from the sheet's list (null for any other action, or a void while the list is empty). */
public record ValidStatusChange(String sheetId, String user, ClaimStatus.Action action, String reason) {
}

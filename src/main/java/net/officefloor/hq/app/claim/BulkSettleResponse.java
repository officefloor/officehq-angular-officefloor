package net.officefloor.hq.app.claim;

/** How many of the selected claims were settled (a claim sent to PENDING counts) and how many were refused, and the
 *  number of the sheet's last settle batch ("" when there has been none). */
public record BulkSettleResponse(int settled, int refused, String lastBatch) {
}

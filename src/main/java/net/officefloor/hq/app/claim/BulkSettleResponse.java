package net.officefloor.hq.app.claim;

/**
 * How many of the selected claims were settled (or sent to PENDING), and how many were refused, and the
 * number of the sheet's last settle batch after it (null: none yet).
 */
public record BulkSettleResponse(int settled, int refused, Integer lastBatch) {
}

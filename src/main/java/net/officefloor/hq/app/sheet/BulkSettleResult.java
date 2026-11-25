package net.officefloor.hq.app.sheet;

/** The answer to a bulk settle: the sheet after it, how many selected claims were settled (SETTLED or PENDING) and
 *  how many refused. */
public record BulkSettleResult(Sheet sheet, int settled, int refused) {
}

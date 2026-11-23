package net.officefloor.hq.app.claim;

/** How many of the selected claims a bulk settle settled (a claim left PENDING counts) and how many it refused. */
public record BulkSettleResult(int settled, int refused) {
}

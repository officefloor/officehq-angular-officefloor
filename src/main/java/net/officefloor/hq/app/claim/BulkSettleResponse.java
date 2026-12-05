package net.officefloor.hq.app.claim;

/** How many of the selected claims a bulk settle settled (or moved to PENDING) and how many it refused. */
public record BulkSettleResponse(int settled, int refused) {
}

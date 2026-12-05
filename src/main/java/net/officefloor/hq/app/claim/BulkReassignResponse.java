package net.officefloor.hq.app.claim;

/** How many of the selected claims a bulk reassign moved and how many it refused. */
public record BulkReassignResponse(int reassigned, int refused) {
}

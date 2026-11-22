package net.officefloor.hq.app.claim;

/** How many of the selected claims were moved to the person and how many were refused. */
public record BulkReassignResponse(int reassigned, int refused) {
}

package net.officefloor.hq.app.sheet;

/** The answer to a bulk reassign: the sheet after it, how many selected claims were moved and how many refused. */
public record BulkReassignResult(Sheet sheet, int reassigned, int refused) {
}

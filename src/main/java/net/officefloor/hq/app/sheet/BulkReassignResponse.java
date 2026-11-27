package net.officefloor.hq.app.sheet;

/** The sheet after a bulk move, with how many of the selected claims were moved and how many refused. */
public record BulkReassignResponse(SheetResponse sheet, int reassigned, int refused) {
}

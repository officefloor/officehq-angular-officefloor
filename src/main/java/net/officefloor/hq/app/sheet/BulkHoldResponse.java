package net.officefloor.hq.app.sheet;

/** The sheet after a bulk hold, with how many of the selected people were held. */
public record BulkHoldResponse(SheetResponse sheet, int held) {
}

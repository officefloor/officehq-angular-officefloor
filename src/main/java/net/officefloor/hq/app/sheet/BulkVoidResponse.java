package net.officefloor.hq.app.sheet;

/** The sheet after a bulk void, with how many of the selected claims were voided and how many refused. */
public record BulkVoidResponse(SheetResponse sheet, int voided, int refused) {
}

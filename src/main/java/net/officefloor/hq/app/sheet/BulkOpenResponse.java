package net.officefloor.hq.app.sheet;

/** The sheet after a bulk open, with how many of the selected claims were opened and how many refused. */
public record BulkOpenResponse(SheetResponse sheet, int opened, int refused) {
}

package net.officefloor.hq.app.sheet;

/** The sheet after a bulk re-date, with how many of the selected claims were re-dated and how many refused. */
public record BulkRedateResponse(SheetResponse sheet, int redated, int refused) {
}

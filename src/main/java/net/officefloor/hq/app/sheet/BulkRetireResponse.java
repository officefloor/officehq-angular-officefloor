package net.officefloor.hq.app.sheet;

/** The sheet after a bulk retire, with how many of the selected people were retired. */
public record BulkRetireResponse(SheetResponse sheet, int retired) {
}

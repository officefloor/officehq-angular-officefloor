package net.officefloor.hq.app.sheet;

/** The sheet after a bulk settle, with how many of the selected claims were settled and how many refused. */
public record BulkSettleResponse(SheetResponse sheet, int settled, int refused) {
}

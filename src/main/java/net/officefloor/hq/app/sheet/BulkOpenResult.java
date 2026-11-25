package net.officefloor.hq.app.sheet;

/** The answer to a bulk open: the sheet after it, how many selected claims were opened and how many refused. */
public record BulkOpenResult(Sheet sheet, int opened, int refused) {
}

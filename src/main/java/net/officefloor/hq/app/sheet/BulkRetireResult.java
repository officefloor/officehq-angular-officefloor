package net.officefloor.hq.app.sheet;

/** The answer to a bulk retire: the sheet after it and how many selected people were retired. */
public record BulkRetireResult(Sheet sheet, int retired) {
}

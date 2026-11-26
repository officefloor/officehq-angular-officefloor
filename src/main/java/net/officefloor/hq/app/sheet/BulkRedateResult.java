package net.officefloor.hq.app.sheet;

/** The answer to a bulk re-date: the sheet after it, how many selected claims were re-dated and how many refused. */
public record BulkRedateResult(Sheet sheet, int redated, int refused) {
}

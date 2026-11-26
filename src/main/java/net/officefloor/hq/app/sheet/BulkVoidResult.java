package net.officefloor.hq.app.sheet;

/** The answer to a bulk void: the sheet after it, how many selected claims were voided and how many refused. */
public record BulkVoidResult(Sheet sheet, int voided, int refused) {
}

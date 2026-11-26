package net.officefloor.hq.app.sheet;

/** The answer to a bulk hold: the sheet after it and how many selected people were held. */
public record BulkHoldResult(Sheet sheet, int held) {
}

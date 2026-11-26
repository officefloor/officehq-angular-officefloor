package net.officefloor.hq.app.sheet;

/** The answer to an import of rates: the sheet after it and how many rates were set. */
public record ImportRatesResult(Sheet sheet, int set) {
}

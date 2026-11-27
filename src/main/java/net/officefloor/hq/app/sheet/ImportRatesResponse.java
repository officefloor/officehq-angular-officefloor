package net.officefloor.hq.app.sheet;

/** The sheet after an import of rates, with how many rates were set. */
public record ImportRatesResponse(SheetResponse sheet, int set) {
}

package net.officefloor.hq.app.sheet;

/** The answer to generating periods: the sheet after it and how many periods were made. */
public record GeneratePeriodsResult(Sheet sheet, int made) {
}

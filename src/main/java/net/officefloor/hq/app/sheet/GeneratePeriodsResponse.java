package net.officefloor.hq.app.sheet;

/** The sheet after generating monthly periods, with how many were made. */
public record GeneratePeriodsResponse(SheetResponse sheet, int made) {
}

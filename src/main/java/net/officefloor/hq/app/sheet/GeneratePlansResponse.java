package net.officefloor.hq.app.sheet;

/** The sheet after generating the plans' claims, with how many were made. */
public record GeneratePlansResponse(SheetResponse sheet, int made) {
}

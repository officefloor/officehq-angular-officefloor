package net.officefloor.hq.app.period;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a generate of periods: the sheet as it is now and how many periods were made. */
public record GeneratePeriodsResponse(SheetResponse sheet, int made) {
}

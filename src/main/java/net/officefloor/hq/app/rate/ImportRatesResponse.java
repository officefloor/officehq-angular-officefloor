package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a rate import: the sheet as it is now and how many rates were set. */
public record ImportRatesResponse(SheetResponse sheet, int set) {
}

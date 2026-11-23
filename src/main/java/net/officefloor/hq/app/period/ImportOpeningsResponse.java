package net.officefloor.hq.app.period;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a paste of opening balances: the sheet as it is now and how many lines went through. */
public record ImportOpeningsResponse(SheetResponse sheet, int set) {
}

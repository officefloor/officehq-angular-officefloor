package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a generate of the plans: the sheet as it is now and how many claims were made. */
public record GeneratePlansResponse(SheetResponse sheet, int made) {
}

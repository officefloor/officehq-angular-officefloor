package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a bulk open: the sheet as it is now and the counts of claims opened and refused. */
public record BulkOpenResponse(SheetResponse sheet, int opened, int refused) {
}

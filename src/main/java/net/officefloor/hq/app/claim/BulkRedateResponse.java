package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a bulk re-date: the sheet as it is now and the counts of claims re-dated and refused. */
public record BulkRedateResponse(SheetResponse sheet, int redated, int refused) {
}

package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a bulk void: the sheet as it is now and the counts of claims voided and refused. */
public record BulkVoidResponse(SheetResponse sheet, int voided, int refused) {
}

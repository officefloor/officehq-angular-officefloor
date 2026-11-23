package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a bulk move: the sheet as it is now and the counts of claims moved and refused. */
public record BulkReassignResponse(SheetResponse sheet, int reassigned, int refused) {
}

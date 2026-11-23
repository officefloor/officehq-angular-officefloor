package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a bulk settle: the sheet as it is now and the counts of claims settled and refused. */
public record BulkSettleResponse(SheetResponse sheet, int settled, int refused) {
}

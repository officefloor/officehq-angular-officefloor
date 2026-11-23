package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a bulk retire: the sheet as it is now and how many people were retired. */
public record BulkRetireResponse(SheetResponse sheet, int retired) {
}

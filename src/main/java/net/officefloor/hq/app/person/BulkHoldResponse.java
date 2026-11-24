package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a bulk hold: the sheet as it is now and how many people were held. */
public record BulkHoldResponse(SheetResponse sheet, int held) {
}

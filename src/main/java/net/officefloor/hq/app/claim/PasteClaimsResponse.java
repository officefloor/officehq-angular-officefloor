package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a paste of claims: the sheet as it is now and how many claims were added. */
public record PasteClaimsResponse(SheetResponse sheet, int added) {
}

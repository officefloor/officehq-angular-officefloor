package net.officefloor.hq.app.sheet;

/** The sheet after a paste of claims, with how many claims were added. */
public record PasteClaimsResponse(SheetResponse sheet, int added) {
}

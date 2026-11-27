package net.officefloor.hq.app.sheet;

/** The sheet after a paste of opening balances, with how many lines went through. */
public record ImportOpeningsResponse(SheetResponse sheet, int added) {
}

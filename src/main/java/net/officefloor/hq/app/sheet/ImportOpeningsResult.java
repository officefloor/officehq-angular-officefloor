package net.officefloor.hq.app.sheet;

/** The answer to a paste of opening balances: the sheet after it and how many lines went through. */
public record ImportOpeningsResult(Sheet sheet, int set) {
}

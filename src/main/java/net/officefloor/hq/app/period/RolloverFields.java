package net.officefloor.hq.app.period;

/** A rollover once validated: the old fiscal year's dates and the next fiscal year's dates. */
public record RolloverFields(int year, GenerateFields old, GenerateFields next) {
}

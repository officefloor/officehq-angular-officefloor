package net.officefloor.hq.app.sheet;

/** The body of a year-end rollover: the fiscal year being closed (yyyy, as in FY<yyyy>). */
public record RolloverRequest(String year) {
}

package net.officefloor.hq.app.period;

/** Who rolls the year over, and the fiscal year being closed out (yyyy, the calendar year its first day falls in). */
public record RolloverRequest(String by, String year) {
}

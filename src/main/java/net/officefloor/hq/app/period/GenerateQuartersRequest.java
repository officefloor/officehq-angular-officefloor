package net.officefloor.hq.app.period;

/** Who generates a calendar year's quarterly periods, and the year (yyyy). */
public record GenerateQuartersRequest(String by, String year) {
}

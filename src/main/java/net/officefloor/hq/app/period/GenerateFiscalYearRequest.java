package net.officefloor.hq.app.period;

/** Who generates a fiscal year's monthly periods, and the fiscal year (yyyy, the calendar year its first day falls in). */
public record GenerateFiscalYearRequest(String by, String year) {
}

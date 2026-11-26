package net.officefloor.hq.app.sheet;

/** The body of adding a period: a name (required, unique on the sheet) and a from and to date (yyyy-mm-dd, inclusive). */
public record PeriodRequest(String name, String from, String to) {
}

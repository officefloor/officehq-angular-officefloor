package net.officefloor.hq.app.sheet;

/** A calendar month (yyyy-mm) some claim on the sheet is dated in and the dues, two decimals, of its claims that count. */
public record MonthDueResponse(String month, String dueTotal) {
}

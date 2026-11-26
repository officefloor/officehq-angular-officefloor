package net.officefloor.hq.app.sheet;

/**
 * A person's due-total for a period of the sheet: the dues shown now of their claims whose due-by falls in it that counted by the
 * status their log records at the end of the period's last day (none: added after; deferred and held claims left out
 * as live; n/a skipped, two decimals); once the period is closed, the figure fixed when it was closed (0.00 for a person added later).
 */
public record PeriodDue(String period, String dueTotal) {
}

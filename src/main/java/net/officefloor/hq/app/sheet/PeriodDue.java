package net.officefloor.hq.app.sheet;

/**
 * A person's due-total for a period of the sheet: the dues shown now of their claims whose due-by falls in it that counted by the
 * status their log records at the end of the period's last day (none: added after; deferred claims left out
 * as live, held ones counted; n/a skipped, two decimals); once the period is closed, the figure fixed when it was closed (0.00 for a person added later).
 * {@code carried}: the dues shown now of their counting claims whose period ended before this one starts and that were
 * still OPEN or PENDING by their status log at the end of this period's last day (two decimals, 0.00 when none).
 */
public record PeriodDue(String period, String dueTotal, String carried) {
}

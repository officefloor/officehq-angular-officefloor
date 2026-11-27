package net.officefloor.hq.app.sheet;

/**
 * A person's due-total for a period of the sheet: the due of their counted claims dated in it, two decimals
 * (for a closed period, the figure fixed when it was closed; 0.00 for a person added after); and the carried
 * figure: the due of their counted claims belonging to a period ending before this one starts that were still
 * OPEN or PENDING at the end of this period (by the status log), two decimals (for a closed or soft-closed
 * period, the figure fixed when it was closed; 0.00 for a person added after).
 */
public record PersonPeriodResponse(String name, String dueTotal, String carried) {
}

package net.officefloor.hq.app.sheet;

/**
 * A person's due-total for a period of the sheet: the dues of their counting claims dated in it (n/a skipped, two
 * decimals); once the period is closed, the figure fixed when it was closed (0.00 for a person added later).
 */
public record PeriodDue(String period, String dueTotal) {
}

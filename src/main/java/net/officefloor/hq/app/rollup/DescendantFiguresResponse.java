package net.officefloor.hq.app.rollup;

/**
 * The figures of a sheet's descendants added up: how many sheets, how many people, their due-totals and
 * overdue-totals (each sheet's total as that sheet shows it), two decimals.
 */
public record DescendantFiguresResponse(int sheets, int people, String dueTotal, String overdueTotal) {
}

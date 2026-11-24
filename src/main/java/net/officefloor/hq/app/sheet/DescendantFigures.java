package net.officefloor.hq.app.sheet;

/** The figures of a sheet's descendants added up: their people, due-totals and overdue-totals (two decimals). */
public record DescendantFigures(int sheets, int people, String dueTotal, String overdueTotal) {
}

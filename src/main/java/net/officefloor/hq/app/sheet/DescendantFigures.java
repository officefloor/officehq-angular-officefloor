package net.officefloor.hq.app.sheet;

/** The figures of a sheet's descendants added up: their people, due-totals and overdue-totals (two
 *  decimals); and the sheet's own figures as they stand now (ownPeople, ownDueTotal, ownOverdueTotal). */
public record DescendantFigures(int sheets, int people, String dueTotal, String overdueTotal, int ownPeople,
        String ownDueTotal, String ownOverdueTotal) {
}

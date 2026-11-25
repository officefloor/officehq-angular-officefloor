package net.officefloor.hq.app.sheet;

/** The figures of a sheet's descendants added up: their people, due-totals and overdue-totals (two
 *  decimals); and the sheet's own figures (ownPeople, ownDueTotal, ownOverdueTotal); all as they stand
 *  now, or as of the date asked for. Over the whole tree (the sheet and its descendants): per grade,
 *  the due-totals of the people on it (retired people left out) added up (gradeDueTotals); per claim
 *  status, how many claims have it (statusCounts). */
public record DescendantFigures(int sheets, int people, String dueTotal, String overdueTotal, int ownPeople,
        String ownDueTotal, String ownOverdueTotal, java.util.Map<String, String> gradeDueTotals,
        java.util.Map<String, Integer> statusCounts) {
}

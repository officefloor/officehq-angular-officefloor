package net.officefloor.hq.app.rollup;

/**
 * The figures of a sheet's descendants added up: how many sheets, how many people, their due-totals and
 * overdue-totals (each sheet's total as that sheet shows it), two decimals. Always read live, whatever the screen's
 * as-of date; {@code ownPeople}, {@code ownDueTotal} and {@code ownOverdueTotal} are the sheet's own figures as it
 * stands now, which the consolidated figures use while the screen shows the sheet as of a date. {@code gradeDueTotals}
 * holds, per grade, the due-totals of the people on it (retired people left out) added up, and {@code statusCounts}
 * per status the number of claims in it; the {@code own} ones are the sheet's own.
 */
public record DescendantFiguresResponse(int sheets, int people, String dueTotal, String overdueTotal, int ownPeople,
        String ownDueTotal, String ownOverdueTotal, java.util.Map<String, String> gradeDueTotals,
        java.util.Map<String, Integer> statusCounts, java.util.Map<String, String> ownGradeDueTotals,
        java.util.Map<String, Integer> ownStatusCounts) {
}

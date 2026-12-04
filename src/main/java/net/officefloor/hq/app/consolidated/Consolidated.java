package net.officefloor.hq.app.consolidated;

/**
 * The figures of a sheet's descendants (its children, their children and so on; the sheet itself left
 * out): how many people they hold, and their due-totals and overdue-totals (each as that sheet shows it)
 * added up, two decimals. ownPeopleCount, ownDueTotal and ownOverdueTotal are the sheet's own figures, read
 * the same way (as of the date when one is asked for). gradeDueTotals are, per grade, the due-totals of the
 * descendants' people on that grade (in force on their sheet's today; retired people left out, n/a adding
 * nothing) added up, two decimals; statusCounts, per status, how many of the descendants' claims have it.
 * dueFigures are each descendant person's due-total (n/a left out) and overdueFigures each one's overdue-total,
 * two decimals, so the trim can be applied once over the whole tree; names are, per descendant person, their
 * name followed by their aliases, so a person on several sheets of the tree is counted once; settledFigures,
 * openFigures and cutFigures are each descendant person's settled-total, open-total and cut total, two decimals,
 * for the trim over the whole tree.
 */
public record Consolidated(int peopleCount, String dueTotal, String overdueTotal, int ownPeopleCount,
        String ownDueTotal, String ownOverdueTotal, java.util.Map<String, String> gradeDueTotals,
        java.util.Map<String, Integer> statusCounts, java.util.List<String> dueFigures,
        java.util.List<String> overdueFigures, java.util.List<java.util.List<String>> names,
        java.util.List<String> settledFigures, java.util.List<String> openFigures, java.util.List<String> cutFigures) {
}

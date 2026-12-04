package net.officefloor.hq.app.consolidated;

/**
 * The figures of a sheet's descendants (its children, their children and so on; the sheet itself left
 * out): how many people they hold, and their due-totals and overdue-totals (each as that sheet shows it)
 * added up, two decimals. ownPeopleCount, ownDueTotal and ownOverdueTotal are the sheet's own figures, read
 * the same way (as of the date when one is asked for).
 */
public record Consolidated(int peopleCount, String dueTotal, String overdueTotal, int ownPeopleCount,
        String ownDueTotal, String ownOverdueTotal) {
}

package net.officefloor.hq.app.consolidated;

/**
 * The figures of a sheet's descendants (its children, their children and so on; the sheet itself left
 * out): how many people they hold, and their due-totals and overdue-totals (each as that sheet shows it)
 * added up, two decimals. ownPeopleCount, ownDueTotal and ownOverdueTotal are the sheet's own figures as it
 * stands now (never as of a date): the screen adds these, rather than what it shows, while it shows the sheet
 * as of a date.
 */
public record Consolidated(int peopleCount, String dueTotal, String overdueTotal, int ownPeopleCount,
        String ownDueTotal, String ownOverdueTotal) {
}

package net.officefloor.hq.app.consolidated;

/**
 * The figures of a sheet's descendants (its children, their children and so on; the sheet itself not
 * included): the number of people (retired included), and the due-totals and overdue-totals of each
 * descendant as that sheet shows them, added up (two decimals). The sheet's own figures come with
 * them (selfPeopleCount, selfDueTotal, selfOverdueTotal). While an as-of date is set, every one of these
 * figures is as of that date: each sheet as it stood at the end of that day, with that date as its today.
 */
public record ConsolidatedResponse(int peopleCount, String dueTotal, String overdueTotal, int selfPeopleCount,
        String selfDueTotal, String selfOverdueTotal) {
}

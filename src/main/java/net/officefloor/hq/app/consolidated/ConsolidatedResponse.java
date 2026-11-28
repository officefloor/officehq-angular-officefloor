package net.officefloor.hq.app.consolidated;

/**
 * The figures of a sheet's descendants (its children, their children and so on; the sheet itself not
 * included): the number of people (retired included), and the due-totals and overdue-totals of each
 * descendant as that sheet shows them, added up (two decimals). The sheet's own live figures come with
 * them (selfPeopleCount, selfDueTotal, selfOverdueTotal), so the consolidated figures stay live while an
 * as-of date is set.
 */
public record ConsolidatedResponse(int peopleCount, String dueTotal, String overdueTotal, int selfPeopleCount,
        String selfDueTotal, String selfOverdueTotal) {
}

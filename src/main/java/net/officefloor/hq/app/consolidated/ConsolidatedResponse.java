package net.officefloor.hq.app.consolidated;

/**
 * The figures of a sheet's descendants (its children, their children and so on; the sheet itself not
 * included): the number of people (retired included), and the due-totals and overdue-totals of each
 * descendant as that sheet shows them, added up (two decimals).
 */
public record ConsolidatedResponse(int peopleCount, String dueTotal, String overdueTotal) {
}

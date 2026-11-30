package net.officefloor.hq.app.statement;

/**
 * The figures of a sheet's descendants (its children — the sheets naming it as their parent — their
 * children, and so on), the sheet itself left out: the number of people on them, and each sheet's
 * due-total and overdue-total as that sheet shows it, added up.
 */
public record DescendantsResponse(int peopleCount, String dueTotal, String overdueTotal) {
}

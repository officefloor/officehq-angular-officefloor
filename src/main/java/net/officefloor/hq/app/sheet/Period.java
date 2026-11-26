package net.officefloor.hq.app.sheet;

/**
 * A period of a sheet, as sent to the screen: its name, from and to dates (yyyy-MM-dd, inclusive), due-total (the
 * sum of the people's figures for it, each claim counted by its status at the end of the period's last day, n/a skipped, two decimals; once closed, the figure fixed when it was
 * closed) and whether it is closed; fy: the fiscal year (FY<yyyy>) its from-date falls in; soft: soft-closed (closed is true, its figures are fixed, but its claims can still
 * be added and changed).
 * cap: the most OPEN or PENDING claims a person may have in it, null for none.
 * classicDueTotal: the classic due-total: the due shown of its claims counting by their status now (OPEN, SETTLED and
 * PENDING), n/a skipped, two decimals; once closed, the figure fixed when it was closed (each claim then counted by its
 * status at the end of the period's last day).
 * locked: a steward locked it; a locked period cannot be reopened.
 * claimsCount: how many claims belong to it (their due-by falls in it), VOID and DELETED claims left out.
 */
public record Period(String name, String from, String to, String dueTotal, boolean closed, boolean soft, String fy,
        String cap, String classicDueTotal, boolean locked, int claimsCount) {
}

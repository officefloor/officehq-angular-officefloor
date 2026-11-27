package net.officefloor.hq.app.sheet;

/**
 * A period of a sheet: its name, its from and to dates (yyyy-mm-dd, inclusive) and its due-total: the sum of
 * the dues (as shown now) of the claims dated in it that counted (OPEN, PENDING or SETTLED, as their status log
 * records them at the end of its last day; deferred claims, and open claims of a retired person, left out as the live rules say), with two
 * decimals (for a closed period, the due-total it had when it was closed), and whether it is closed, and whether it is soft-closed (its figures fixed when it was soft-closed).
 * classicDueTotal is its classic due-total: the dues (as shown now) of the claims whose due-by falls in it that count
 * by their status now (OPEN, PENDING or SETTLED), two decimals; for a closed or soft-closed period, the figure fixed when it was closed.
 * locked is whether a steward locked it (a locked period cannot be reopened).
 * added is its place (0 first) in the order the sheet's periods were added.
 * claimsCount is how many claims belong to it (their due-by falls in it), VOID and DELETED claims left out.
 * fy is the fiscal year (FY<yyyy>) its from-date falls in. cap is its cap on OPEN or PENDING claims per person (null when none).
 */
public record PeriodResponse(String name, String from, String to, String dueTotal, boolean closed, boolean soft, String fy, Integer cap,
        String classicDueTotal, boolean locked, int added, int claimsCount) {
}

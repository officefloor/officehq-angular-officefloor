package net.officefloor.hq.app.statement;

/**
 * The figures of a sheet's descendants (its children — the sheets naming it as their parent — their
 * children, and so on), the sheet itself left out: the number of people on them, and each sheet's
 * due-total and overdue-total as that sheet shows it, added up. The sheet's own figures as it stands now
 * ({@code own*}) come with them, for a screen showing the sheet as of an earlier date. Per grade, the
 * due-totals of the people on it on each sheet's today (retired people left out) added up over the
 * descendants; per status, the count of the descendants' claims in it.
 */
public record DescendantsResponse(int peopleCount, String dueTotal, String overdueTotal, int ownPeopleCount,
        String ownDueTotal, String ownOverdueTotal, java.util.Map<String, String> gradeDueTotals,
        java.util.Map<String, Integer> statusCounts) {
}

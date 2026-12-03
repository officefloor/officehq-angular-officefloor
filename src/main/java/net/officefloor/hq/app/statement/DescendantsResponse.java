package net.officefloor.hq.app.statement;

/**
 * The figures of a sheet's descendants (its children — the sheets naming it as their parent — their
 * children, and so on), the sheet itself left out: the number of people on them, and each sheet's
 * due-total and overdue-total as that sheet shows it, added up. The sheet's own figures as it stands now
 * ({@code own*}) come with them, for a screen showing the sheet as of an earlier date. Per grade, the
 * due-totals of the people on it on each sheet's today (retired people left out) added up over the
 * descendants; per status, the count of the descendants' claims in it. {@code people} holds each
 * descendant person (every sheet's, in tree order): their name and aliases and their own due-total ("n/a"
 * when none) overdue-total, settled-total, open-total and cut total — so the tree's figures can be trimmed once over all its people, and people
 * matching by name or alias counted once. {@code overdueCount}: the descendants' overdue claims that count
 * (each sheet's rollup overdue count), added up — for the steward's dashboard over the tree.
 */
public record DescendantsResponse(int peopleCount, String dueTotal, String overdueTotal, int ownPeopleCount,
        String ownDueTotal, String ownOverdueTotal, java.util.Map<String, String> gradeDueTotals,
        java.util.Map<String, Integer> statusCounts, java.util.List<DescendantPerson> people,
        int overdueCount) {

    /** A person on a descendant sheet: their name, their aliases and their figures as their sheet shows them. */
    public record DescendantPerson(String sheet, String name, java.util.List<String> aliases, String dueTotal,
            String overdueTotal, String settledTotal, String openTotal, String cutTotal) {
    }
}

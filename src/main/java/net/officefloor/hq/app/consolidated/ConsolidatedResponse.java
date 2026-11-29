package net.officefloor.hq.app.consolidated;

/**
 * The figures of a sheet's descendants (its children, their children and so on; the sheet itself not
 * included): the number of people (retired included), and the due-totals and overdue-totals of each
 * descendant as that sheet shows them, added up (two decimals). The sheet's own figures come with
 * them (selfPeopleCount, selfDueTotal, selfOverdueTotal). While an as-of date is set, every one of these
 * figures is as of that date: each sheet as it stood at the end of that day, with that date as its today.
 * Per grade (gradeDueTotals), the due-totals of the people (retired people left out) on that grade on their
 * sheet's today, added up over the descendants; per status (statusCounts), how many of the descendants'
 * claims have it. The sheet's own come with them (selfGradeDueTotals, selfStatusCounts).
 * Each person of the descendants (members) and of the sheet itself (selfMembers): their name and aliases,
 * their due-total (null when n/a) and overdue-total, so the tree's figures can be trimmed once over all of
 * its people and its people counted once each (names and aliases matching as names are compared).
 * How many of the descendants' claims that count are overdue (overdueCount), added up as each sheet counts
 * them; the sheet's own come with it (selfOverdueCount).
 */
public record ConsolidatedResponse(int peopleCount, String dueTotal, String overdueTotal, int selfPeopleCount,
        String selfDueTotal, String selfOverdueTotal, java.util.Map<String, String> gradeDueTotals,
        java.util.Map<String, Integer> statusCounts, java.util.Map<String, String> selfGradeDueTotals,
        java.util.Map<String, Integer> selfStatusCounts,
        java.util.List<Member> members, java.util.List<Member> selfMembers, int overdueCount, int selfOverdueCount) {

    /**
     * A person: their name and aliases, due-total (null when n/a) and overdue-total, settled-total, open-total
     * and cut total (two decimals).
     */
    public record Member(java.util.List<String> names, String due, String overdue, String settled, String open,
            String cut) {
    }
}

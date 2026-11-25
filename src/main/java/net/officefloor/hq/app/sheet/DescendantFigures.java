package net.officefloor.hq.app.sheet;

/** The figures of a sheet's descendants added up: their people, due-totals and overdue-totals (two
 *  decimals); and the sheet's own figures (ownPeople, ownDueTotal, ownOverdueTotal); all as they stand
 *  now, or as of the date asked for. Over the whole tree (the sheet and its descendants): per grade,
 *  the due-totals of the people on it (retired people left out) added up (gradeDueTotals); per claim
 *  status, how many claims have it (statusCounts). Each person of the descendants (descendantPeople)
 *  and of the sheet itself (ownPeopleFigures), with their name, aliases, due-total (null when n/a) and
 *  overdue-total, so the tree's totals can be trimmed once over all its people and its people counted
 *  once each across the tree. Over the descendants only (the sheet itself left out): per claim status,
 *  how many claims have it (descendantStatusCounts), and how many claims are overdue and count
 *  (descendantOverdueCount). */
public record DescendantFigures(int sheets, int people, String dueTotal, String overdueTotal, int ownPeople,
        String ownDueTotal, String ownOverdueTotal, java.util.Map<String, String> gradeDueTotals,
        java.util.Map<String, Integer> statusCounts, java.util.List<PersonFigures> descendantPeople,
        java.util.List<PersonFigures> ownPeopleFigures, java.util.Map<String, Integer> descendantStatusCounts,
        int descendantOverdueCount) {

    /** One person's figures on a sheet of the tree: name, aliases, due-total (two decimals; null when
     *  n/a), overdue-total, settled-total, open-total and cut total (two decimals). */
    public record PersonFigures(String name, java.util.List<String> aliases, String dueTotal, String overdueTotal,
            String settledTotal, String openTotal, String cutTotal) {
    }
}

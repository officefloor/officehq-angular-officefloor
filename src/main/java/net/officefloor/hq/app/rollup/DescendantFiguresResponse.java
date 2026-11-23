package net.officefloor.hq.app.rollup;

/**
 * The figures of a sheet's descendants added up: how many sheets, how many people, their due-totals and
 * overdue-totals (each sheet's total as that sheet shows it), two decimals. Always read live, whatever the screen's
 * as-of date; {@code ownPeople}, {@code ownDueTotal} and {@code ownOverdueTotal} are the sheet's own figures as it
 * stands now, which the consolidated figures use while the screen shows the sheet as of a date. {@code gradeDueTotals}
 * holds, per grade, the due-totals of the people on it (retired people left out) added up, and {@code statusCounts}
 * per status the number of claims in it; the {@code own} ones are the sheet's own. {@code persons} lists every person
 * of the descendants (and {@code ownPersons} the sheet's own) with their name, aliases and figures, so the consolidated
 * figures can be trimmed once over the whole tree and people matching by name or alias counted once.
 * {@code overdueCount} is how many claims that count are overdue over the descendants ({@code ownOverdueCount} the
 * sheet's own).
 */
public record DescendantFiguresResponse(int sheets, int people, String dueTotal, String overdueTotal, int ownPeople,
        String ownDueTotal, String ownOverdueTotal, java.util.Map<String, String> gradeDueTotals,
        java.util.Map<String, Integer> statusCounts, java.util.Map<String, String> ownGradeDueTotals,
        java.util.Map<String, Integer> ownStatusCounts, java.util.List<PersonFigures> persons,
        java.util.List<PersonFigures> ownPersons, int overdueCount, int ownOverdueCount) {

    /** One person's figures: {@code dueTotal} null when n/a; their settled-total, open-total and cut total (0.00 when none). */
    public record PersonFigures(String name, java.util.List<String> aliases, String dueTotal, String overdueTotal,
            String settledTotal, String openTotal, String cutTotal) {
        static PersonFigures from(Rollup.Figures f) {
            return new PersonFigures(f.name(), f.aliases(),
                    f.due() == null ? null : f.due().setScale(2).toPlainString(), f.overdue().setScale(2).toPlainString(),
                    f.settled().setScale(2).toPlainString(), f.open().setScale(2).toPlainString(),
                    f.cut().setScale(2).toPlainString());
        }
    }
}

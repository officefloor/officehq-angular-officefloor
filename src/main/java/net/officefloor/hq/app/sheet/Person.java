package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A person kept on a sheet, as sent to the screen. {@code grade} is A, B or C: the one in force on the sheet's today; {@code claimed} is the
 * sum of their OPEN and SETTLED claims' amounts with two decimals; {@code dueTotal} is the sum of their OPEN and
 * SETTLED claims' (already rounded) dues, skipping n/a, 0.00 with none; "n/a" when the grade has no rate on the
 * sheet's today, unless a counting settled claim keeps a frozen due; {@code claims}
 * are listed newest first; {@code version} moves on with every edit of the person; {@code statementCount} is how
 * many statements were taken, {@code statedTotal} and {@code statementDate} the last one's due-total and date (null
 * with none); {@code retired} is whether a retirement date is set (whatever the date), {@code retiredFrom}
 * that date (null when not retired); {@code held} is whether they are on hold: while held, their OPEN claims count in
 * neither claimed nor due-total (nor any sheet or period total); their SETTLED claims still count; {@code overdueCount}
 * and {@code overdueTotal} are how many of their counting claims are overdue and those claims' dues added up (n/a
 * skipped), two decimals; {@code patrons} are the names of the people they named as patrons, sorted, and
 * {@code backing} those patrons' due-totals added up (n/a skipped), 0.00 with none.
 */
public record Person(long id, String name, String grade, String claimed, String dueTotal, List<Claim> claims, int version,
        int statementCount, String statedTotal, String statementDate,
        boolean retired, String retiredFrom, boolean held, int overdueCount, String overdueTotal,
        List<String> patrons, String backing) {
}

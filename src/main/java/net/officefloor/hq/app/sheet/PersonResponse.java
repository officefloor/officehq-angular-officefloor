package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A person on a sheet, with their claims (newest first), claimed (the sum of their OPEN, PENDING and SETTLED claims' amounts) and dueTotal
 * (the sum of their OPEN, PENDING and SETTLED claims' rounded dues; null when their grade has no rate today and no
 * settled claim keeps a due), and their statements: how many were taken, the last one's due-total (null
 * when none was taken or it was n/a) and its date (null when none was taken), and whether they are retired
 * (a retirement date is set, whatever it is) and from when (null when not retired), and whether they are
 * on hold (while held, their OPEN and PENDING claims count in no live total), and how many of their counted claims are
 * overdue and the sum of those claims' dues (two decimals), and their patrons' names (sorted) and backing (their
 * patrons' due-totals added up, skipping n/a; 0.00 with no patrons).
 */
public record PersonResponse(long id, String name, String grade, String claimed, String dueTotal,
        List<ClaimResponse> claims, long version,
        int statementCount, String statedTotal, String statementDate, boolean retired, String retiredFrom, boolean held,
        int overdueCount, String overdueTotal, List<String> patrons, String backing) {
}

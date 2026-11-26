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
 * that date (null when not retired); {@code held} is whether they have any hold, {@code holds} those holds (oldest first): a hold
 * only takes them out of the pools' cuts (their claims count in every total as before), and from the day their retirement date is reached (the sheet's today on or after it) neither do their
 * OPEN and PENDING claims not bound by a statement; their other claims still count; {@code overdueCount}
 * and {@code overdueTotal} are how many of their counting claims are overdue and those claims' dues added up (n/a
 * skipped), two decimals; {@code patrons} are the people they named as patrons, each as "name (grade) share" (100.00 split equally in
 * the order named, rounded half to even, the remainder to the first-named), sorted by name, and {@code backing} the
 * sum over the patrons of their frozen dues of SETTLED claims dated within the 90 days up to and including the
 * sheet's today (n/a skipped) times their share / 100, rounded half to even; 0.00 with none. With a cap on the sheet the
 * cap covers their due-total plus their cut total (their cuts across the pools): the due-total is at most the cap less
 * their cut total (not below 0.00) and {@code excess} is what the sum of their dues plus their cut total is above the
 * cap (0.00 otherwise, and with a due-total of n/a, which is not capped). {@code periodDues} are their due-totals for each period of the sheet, in
 * period order (see {@link PeriodDue}). {@code terms} are their own terms in days in force on the sheet's today, null when none (a claim of theirs is
 * then due by their grade's terms, else the sheet's). {@code active} is whether they have an OPEN or PENDING claim that
 * counts (not deferred, not held out) dated within the 30 days up to and including the sheet's today.
 * {@code aged0to30}, {@code aged31to60} and {@code aged61} are the dues (n/a skipped) of their OPEN and PENDING claims
 * that count, split by the days from the claim's date to the sheet's today (a claim dated after today is 0 to 30),
 * two decimals, 0.00 with none. {@code settledTotal} is the dues of their SETTLED claims that count (frozen figures,
 * corrections included) and {@code openTotal} those of their OPEN and PENDING claims that count (not deferred, not
 * held out), n/a skipped, two decimals, 0.00 with none: together their due-total before the cap.
 * {@code contact} is their contact (trimmed, lower-cased; unique on the sheet), null when none.
 * {@code aliases} are the other names they are found by (quick-add, paste), sorted as names are compared.
 * {@code clashing} is whether their name or an alias of theirs is already used as a name or alias on another sheet of
 * the sheet's tree (its ancestors and descendants that exist); a clashing person's edits are refused until renamed clear.
 * {@code origin} is the sheet they were last transferred from, null when never transferred.
 * {@code retirements} are their past retirements (each ended by unretiring them), oldest first, as "from to to".
 * {@code tags} are their tags, sorted (empty for none); a claim counts for a tag in the tag totals when it or its
 * person carries the tag (once).
 * {@code snapshots} are their snapshot lines, one per SNAPSHOT written for them, oldest first, as "day due-total"
 * (the day being left and their due-total on it).
 * {@code statements} are their statement lines, one per statement still standing (a cancelled one is gone), in the
 * order taken (an as-of statement where it was taken; those a merge brought over after their own), as
 * "statement-date due-total".
 * {@code flag} is the reason they are flagged for while the sheet's today is on or before the flag's until-date,
 * null otherwise (then the flag has no effect).
 * {@code approver} is the user name who may approve or reject their PENDING claims as a steward may, null when none.
 * {@code score} is the settled-total of their SETTLED claims that correct nothing divided by 100, minus 5 for every overdue claim of theirs that counts, rounded
 * half to even to a whole number.
 * {@code timeline} is one line per dated thing about them, in date order (on one date: grade changes, then claims
 * by their line's text, then holds, then retirements, then unretirements), as "date grade G", "date claim amount status",
 * "date hold [to date]", "date retired" and "date unretired".
 */
public record Person(long id, String name, String grade, String claimed, String dueTotal, List<Claim> claims, int version,
        int statementCount, String statedTotal, String statementDate,
        boolean retired, String retiredFrom, boolean held, int overdueCount, String overdueTotal,
        List<String> patrons, String backing, List<Hold> holds, String excess, List<PeriodDue> periodDues, Integer terms,
        boolean active, String aged0to30, String aged31to60, String aged61,
        String settledTotal, String openTotal, String contact, List<String> aliases, boolean clashing, String origin,
        List<String> retirements, List<String> tags, List<String> snapshots,
        List<String> statements, String flag, String approver, long score, List<String> timeline) {

    /** A person whose score is worked out from their settled-total and overdue count. */
    public Person(long id, String name, String grade, String claimed, String dueTotal, List<Claim> claims, int version,
            int statementCount, String statedTotal, String statementDate,
            boolean retired, String retiredFrom, boolean held, int overdueCount, String overdueTotal,
            List<String> patrons, String backing, List<Hold> holds, String excess, List<PeriodDue> periodDues, Integer terms,
            boolean active, String aged0to30, String aged31to60, String aged61,
            String settledTotal, String openTotal, String contact, List<String> aliases, boolean clashing, String origin,
            List<String> retirements, List<String> tags, List<String> snapshots,
            List<String> statements, String flag, String approver, List<String> timeline) {
        this(id, name, grade, claimed, dueTotal, claims, version, statementCount, statedTotal, statementDate, retired,
                retiredFrom, held, overdueCount, overdueTotal, patrons, backing, holds, excess, periodDues, terms, active,
                aged0to30, aged31to60, aged61, settledTotal, openTotal, contact, aliases, clashing, origin, retirements,
                tags, snapshots, statements, flag, approver, scoreOf(settledTotal, overdueCount), timeline);
    }

    /** This person with another due-total and excess (the cap applied). */
    public Person withDueTotal(String dueTotal, String excess) {
        return new Person(id, name, grade, claimed, dueTotal, claims, version, statementCount, statedTotal,
                statementDate, retired, retiredFrom, held, overdueCount, overdueTotal, patrons, backing, holds, excess,
                periodDues, terms, active, aged0to30, aged31to60, aged61, settledTotal, openTotal, contact, aliases,
                clashing, origin, retirements, tags, snapshots, statements, flag, approver, score, timeline);
    }

    /** The timeline lines of a person: grade changes (date to grade), claims, holds, past retirements ("from to to")
     *  and the retirement in force (null when none), in date order; on one date grade changes, then claims (by
     *  their line's text), then holds, then retirements, then unretirements. */
    static List<String> timelineOf(java.util.Map<java.time.LocalDate, String> gradeChanges, List<Claim> claims,
            List<Hold> holds, List<String> pastRetirements, String retiredFrom) {
        record Entry(String date, int kind, String text, long seq, String line) {}
        List<Entry> entries = new java.util.ArrayList<>();
        if (gradeChanges != null) {
            gradeChanges.forEach((d, g) -> entries.add(new Entry(d.toString(), 0, "", 0, d + " grade " + g)));
        }
        for (Claim c : claims) {
            entries.add(new Entry(c.date(), 1, c.amount() + " " + c.status(), c.id(), c.date() + " claim " + c.amount() + " " + c.status()));
        }
        long i = 0;
        for (Hold h : holds) {
            entries.add(new Entry(h.from(), 2, "", i++, h.from() + " hold" + (h.to() == null ? "" : " to " + h.to())));
        }
        i = 0;
        for (String r : pastRetirements) {
            String[] parts = r.split(" to ");
            entries.add(new Entry(parts[0], 3, "", i, parts[0] + " retired"));
            entries.add(new Entry(parts[1], 4, "", i++, parts[1] + " unretired"));
        }
        if (retiredFrom != null) {
            entries.add(new Entry(retiredFrom, 3, "", i, retiredFrom + " retired"));
        }
        entries.sort(java.util.Comparator.comparing(Entry::date).thenComparingInt(Entry::kind)
                .thenComparing(Entry::text).thenComparingLong(Entry::seq));
        return entries.stream().map(Entry::line).toList();
    }

    /** The settled-total / 100 minus 5 per overdue claim, rounded half to even to a whole number. */
    static long scoreOf(String settledTotal, int overdueCount) {
        java.math.BigDecimal settled = settledTotal == null ? java.math.BigDecimal.ZERO : new java.math.BigDecimal(settledTotal);
        return settled.divide(java.math.BigDecimal.valueOf(100))
                .subtract(java.math.BigDecimal.valueOf(5L * overdueCount))
                .setScale(0, java.math.RoundingMode.HALF_EVEN).longValueExact();
    }

    /** Whether a claim of theirs is left out of the live totals: OPEN (or PENDING), not bound by a statement, and
     *  their retirement date reached on the sheet's today. A hold never leaves a claim out. */
    public boolean holdsOut(Claim claim, java.time.LocalDate today) {
        ClaimStatus status = ClaimStatus.valueOf(claim.status());
        return SheetRepository.retiredOut(retiredFrom == null ? null : java.time.LocalDate.parse(retiredFrom),
                        status, claim.stated(), today);
    }
}

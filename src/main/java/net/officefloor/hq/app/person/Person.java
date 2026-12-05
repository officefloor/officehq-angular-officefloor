package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.List;

/**
 * A person on a sheet: a name and a grade (A, B or C) — the one in force on the sheet's today, out of their dated
 * {@code grades} — at a version bumped on every edit, with how many
 * statements they have had, the last one's due-total in cents (null when n/a or none) and its date (null when none),
 * the date they are retired from (null when not retired; set means retired at once, whatever the date), and
 * whether they are on hold (their OPEN claims then count in no live total; SETTLED ones still do), and the ids of
 * the people they have named as their patrons.
 */
public record Person(long id, String sheetId, String name, String grade, long version,
        int statementCount, Long statedTotalCents, LocalDate statementDate, LocalDate retiredFrom, boolean held, List<Long> patronIds,
        List<GradeFrom> grades) {

    /** A person who has had no statement and is not retired. */
    public Person(long id, String sheetId, String name, String grade, long version) {
        this(id, sheetId, name, grade, version, 0, null, null, null, false, List.of(), List.of(new GradeFrom(grade, null)));
    }

    /** The grade in force on a date: the one with the latest from-date on or before it. */
    public String gradeOn(LocalDate date) {
        String g = GradeFrom.inForce(grades, date);
        return g == null ? grade : g;
    }

    /**
     * Whether a claim has a live figure at a grade other than the one in force on the sheet's today: such a
     * claim keeps its figure in the person's due-total even when today's grade has no rate.
     */
    public boolean figuredAtEarlierGrade(net.officefloor.hq.app.claim.Claim c, Long live, LocalDate today) {
        return live != null && !gradeOn(c.date()).equals(gradeOn(today));
    }

    /** Whether the person is retired: a retirement date is set, whatever it is. */
    public boolean retired() {
        return retiredFrom != null;
    }

    /** Whether a claim on this date is refused because it falls after the person's retirement date. */
    public boolean retiredBefore(LocalDate date) {
        return retiredFrom != null && date.isAfter(retiredFrom);
    }

    /** Whether this claim of theirs counts in the live totals: it counts, and is not OPEN while they are held. */
    public boolean countsLive(net.officefloor.hq.app.claim.Claim c) {
        return c.counts() && !(held && c.status() == net.officefloor.hq.app.claim.ClaimStatus.OPEN);
    }
}

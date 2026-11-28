package net.officefloor.hq.app.person;

import java.util.List;

/**
 * A person as the screen reads it, with the version an edit of it must name, and their statements:
 * how many were taken, and the last one's due-total (two decimals; "n/a" when it had none; null before
 * the first) and date (yyyy-mm-dd; null before the first), and the date they are retired from
 * (yyyy-mm-dd; null when not retired: a date set means retired at once, whatever the date), and
 * whether they have any hold, and their holds (their OPEN claims dated within one, unless bound by a
 * statement, count in no live total), and their own terms in days in force on the sheet's today (null: none), and their contact (null: none), and their aliases (sorted ignoring case), and whether they are clashing: their name or an alias is
 * used as a name or alias on another sheet of the sheet's tree (its ancestors and descendants), and the sheet they were transferred from (null: not transferred here), and their past retirements (each from its date to the day they were unretired, earliest first), and their tags (sorted; empty: none), and their snapshot lines (oldest first, each "<the day being left> <due-total>"), and their statement lines (each statement still standing, in the order taken, each "<statement date> <due-total>"), and {@code approver}: the user who may approve or reject their PENDING claims as a steward may ("": none), and {@code flagShown}: the reason of their flag while the sheet's today is on or before its until-date ("": none in force). {@code grade} is the
 * grade in force on the sheet's today; {@code grades} every grade they have, each from its date
 * (the first, from the beginning of time, with a null from-date).
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, String retiredFrom, boolean held, List<GradeFrom> grades,
        List<HoldInterval> holds, Integer terms, String contact, List<String> aliases, boolean clashing, String origin,
        List<PastRetirement> retirements, List<String> tags, List<String> snapshots, List<String> statements,
        String flagShown, String approver) {

    public PersonResponse {
        flagShown = flagShown == null ? "" : flagShown;
        approver = approver == null ? "" : approver;
        tags = tags == null ? List.of() : List.copyOf(tags);
        snapshots = snapshots == null ? List.of() : List.copyOf(snapshots);
        statements = statements == null ? List.of() : List.copyOf(statements);
    }

    /** A person with no approver. */
    public PersonResponse(long id, String name, String grade, long version, int statementCount,
            String statedTotal, String statementDate, String retiredFrom, boolean held, List<GradeFrom> grades,
            List<HoldInterval> holds, Integer terms, String contact, List<String> aliases, boolean clashing, String origin,
            List<PastRetirement> retirements, List<String> tags, List<String> snapshots, List<String> statements,
            String flagShown) {
        this(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, held, grades, holds,
                terms, contact, aliases, clashing, origin, retirements, tags, snapshots, statements, flagShown, "");
    }

    /** A person with no flag in force. */
    public PersonResponse(long id, String name, String grade, long version, int statementCount,
            String statedTotal, String statementDate, String retiredFrom, boolean held, List<GradeFrom> grades,
            List<HoldInterval> holds, Integer terms, String contact, List<String> aliases, boolean clashing, String origin,
            List<PastRetirement> retirements, List<String> tags, List<String> snapshots, List<String> statements) {
        this(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, held, grades, holds,
                terms, contact, aliases, clashing, origin, retirements, tags, snapshots, statements, "");
    }

    /** A person with no statement lines. */
    public PersonResponse(long id, String name, String grade, long version, int statementCount,
            String statedTotal, String statementDate, String retiredFrom, boolean held, List<GradeFrom> grades,
            List<HoldInterval> holds, Integer terms, String contact, List<String> aliases, boolean clashing, String origin,
            List<PastRetirement> retirements, List<String> tags, List<String> snapshots) {
        this(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, held, grades, holds,
                terms, contact, aliases, clashing, origin, retirements, tags, snapshots, List.of());
    }

    /** A person with no snapshot lines. */
    public PersonResponse(long id, String name, String grade, long version, int statementCount,
            String statedTotal, String statementDate, String retiredFrom, boolean held, List<GradeFrom> grades,
            List<HoldInterval> holds, Integer terms, String contact, List<String> aliases, boolean clashing, String origin,
            List<PastRetirement> retirements, List<String> tags) {
        this(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, held, grades, holds,
                terms, contact, aliases, clashing, origin, retirements, tags, List.of());
    }

    /** A person with no tags. */
    public PersonResponse(long id, String name, String grade, long version, int statementCount,
            String statedTotal, String statementDate, String retiredFrom, boolean held, List<GradeFrom> grades,
            List<HoldInterval> holds, Integer terms, String contact, List<String> aliases, boolean clashing, String origin,
            List<PastRetirement> retirements) {
        this(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, held, grades, holds,
                terms, contact, aliases, clashing, origin, retirements, List.of());
    }

    /** A person with no statement taken yet, who has had only one grade. */
    public PersonResponse(long id, String name, String grade, long version) {
        this(id, name, grade, version, 0, null, null, null, false, List.of(new GradeFrom(null, grade)), List.of(), null, null, List.of(), false, null, List.of());
    }

    /** Whether a date (yyyy-mm-dd) falls within one of the person's holds. */
    public boolean heldOn(String date) {
        return HoldInterval.any(holds, date);
    }

    /** Whether the person's retirement date is reached on a date: retired, and the date on or after it. */
    public boolean retiredOn(java.time.LocalDate date) {
        return retiredFrom != null && date != null && date.toString().compareTo(retiredFrom) >= 0;
    }

    /** The grade in force on a date (yyyy-mm-dd). */
    public String gradeOn(String date) {
        String g = GradeFrom.at(grades, date);
        return g == null ? grade : g;
    }
}

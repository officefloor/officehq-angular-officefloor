package net.officefloor.hq.app.person;

/**
 * A person as the screen sees it, with their statement count and the last statement's due-total and
 * date as yyyy-mm-dd (both null before any statement), whether they are retired and from when, whether they have any hold and every hold (oldest first), the grade in force on the sheet's today and every dated grade (oldest first), their own terms in days in force on the sheet's today (blank for none), their contact (blank for none), their past retirements (oldest first), their tags (sorted and comma separated; blank for none), their snapshot lines and statement lines ("<date> <due-total>", oldest first; null where not worked out), and whether their name or an alias is also used on another sheet of the sheet's tree (null where not worked out: the screen keeps what it showed).
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom,
        boolean held, java.util.List<HoldSpan> holds, java.util.List<GradeFrom> grades, String terms, String contact, Boolean clashing, String origin,
        java.util.List<RetirementSpan> retirements, String tags, java.util.List<String> snapshots,
        java.util.List<String> statementLines, String flagReason, String flagUntil, String approver) {

    /**
     * The person with their flag as stored (reason and until-date, yyyy-mm-dd), whether in force or not;
     * none gives blanks. Without this the flag is null: not worked out, the screen keeps what it showed.
     */
    public PersonResponse withFlag(PersonFlag flag) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retired,
                retiredFrom, held, holds, grades, terms, contact, clashing, origin, retirements, tags, snapshots,
                statementLines, flag == null ? "" : flag.reason(), flag == null ? "" : flag.until().toString(), approver);
    }

    /** The person with their approver as stored (blank for none). Without this it is null: the screen keeps what it showed. */
    public PersonResponse withApprover(String approver) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retired,
                retiredFrom, held, holds, grades, terms, contact, clashing, origin, retirements, tags, snapshots,
                statementLines, flagReason, flagUntil, approver == null ? "" : approver);
    }

    /** A past retirement as the screen sees it: its from-date and the day unretired (yyyy-mm-dd). */
    public record RetirementSpan(String from, String to) {
    }


    /** A dated grade as the screen sees it: the grade and its from-date (yyyy-mm-dd; null for the beginning of time). */
    public record GradeFrom(String grade, String from) {
    }

    /** A hold as the screen sees it: its from-date and to-date (yyyy-mm-dd; to is null for no end). */
    public record HoldSpan(String from, String to) {
    }


    public static PersonResponse from(Person person) {
        return from(person, null);
    }

    /** The person as the screen sees it, with whether their name or an alias clashes with another sheet of the tree. */
    public static PersonResponse from(Person person, Boolean clashing) {
        return from(person, clashing, null);
    }

    /** As above, with the sheet they were transferred from (blank for none; null where not worked out: the screen keeps what it showed). */
    public static PersonResponse from(Person person, Boolean clashing, String origin) {
        return from(person, clashing, origin, null);
    }

    /** As above, with their snapshot lines, oldest first (null where not worked out: the screen keeps what it showed). */
    public static PersonResponse from(Person person, Boolean clashing, String origin, java.util.List<String> snapshots) {
        return from(person, clashing, origin, snapshots, null);
    }

    /** As above, with their statement lines, one per statement still standing, oldest first by date (null where not worked out). */
    public static PersonResponse from(Person person, Boolean clashing, String origin, java.util.List<String> snapshots,
            java.util.List<String> statementLines) {
        return new PersonResponse(person.id(), person.name(), person.grade(), person.version(),
                person.statementCount(), person.statedTotal(),
                person.statementDate() == null ? null : person.statementDate().toString(),
                person.retired(), person.retiredFrom() == null ? null : person.retiredFrom().toString(),
                person.held(), person.holds().stream()
                        .map(h -> new HoldSpan(h.from().toString(), h.to() == null ? null : h.to().toString())).toList(),
                person.grades().stream()
                        .map(g -> new GradeFrom(g.grade(), g.from() == null ? null : g.from().toString())).toList(),
                person.termsNow() == null ? "" : person.termsNow().toString(),
                person.contact() == null ? "" : person.contact(), clashing, origin,
                person.retirements().stream().map(r -> new RetirementSpan(r.from().toString(), r.to().toString())).toList(),
                person.tags() == null ? "" : person.tags(), snapshots, statementLines, null, null, null);
    }
}

package net.officefloor.hq.app.person;

/**
 * A person as the screen sees it, with their statement count and the last statement's due-total and
 * date as yyyy-mm-dd (both null before any statement), whether they are retired and from when, whether they have any hold and every hold (oldest first), the grade in force on the sheet's today and every dated grade (oldest first), their own terms in days (blank for none), and their contact (blank for none).
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom,
        boolean held, java.util.List<HoldSpan> holds, java.util.List<GradeFrom> grades, String terms, String contact) {

    /** A dated grade as the screen sees it: the grade and its from-date (yyyy-mm-dd; null for the beginning of time). */
    public record GradeFrom(String grade, String from) {
    }

    /** A hold as the screen sees it: its from-date and to-date (yyyy-mm-dd; to is null for no end). */
    public record HoldSpan(String from, String to) {
    }


    public static PersonResponse from(Person person) {
        return new PersonResponse(person.id(), person.name(), person.grade(), person.version(),
                person.statementCount(), person.statedTotal(),
                person.statementDate() == null ? null : person.statementDate().toString(),
                person.retired(), person.retiredFrom() == null ? null : person.retiredFrom().toString(),
                person.held(), person.holds().stream()
                        .map(h -> new HoldSpan(h.from().toString(), h.to() == null ? null : h.to().toString())).toList(),
                person.grades().stream()
                        .map(g -> new GradeFrom(g.grade(), g.from() == null ? null : g.from().toString())).toList(),
                person.terms() == null ? "" : person.terms().toString(),
                person.contact() == null ? "" : person.contact());
    }
}

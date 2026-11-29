package net.officefloor.hq.app.person;

/**
 * A person as the screen sees it, with their statement count and the last statement's due-total and
 * date as yyyy-mm-dd (both null before any statement), whether they are retired and from when, whether they are on hold, the grade in force on the sheet's today and every dated grade (oldest first).
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom,
        boolean held, java.util.List<GradeFrom> grades) {

    /** A dated grade as the screen sees it: the grade and its from-date (yyyy-mm-dd; null for the beginning of time). */
    public record GradeFrom(String grade, String from) {
    }


    public static PersonResponse from(Person person) {
        return new PersonResponse(person.id(), person.name(), person.grade(), person.version(),
                person.statementCount(), person.statedTotal(),
                person.statementDate() == null ? null : person.statementDate().toString(),
                person.retired(), person.retiredFrom() == null ? null : person.retiredFrom().toString(),
                person.held(), person.grades().stream()
                        .map(g -> new GradeFrom(g.grade(), g.from() == null ? null : g.from().toString())).toList());
    }
}

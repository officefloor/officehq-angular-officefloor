package net.officefloor.hq.app.person;

/**
 * A person as the screen shows it, with the version an edit of it must name, how many statements
 * have been taken of them, the last statement's due-total and date (null before the first), and the
 * date they are retired from (null when not retired), and whether they are on hold. {@code grade} is
 * the grade in force on the sheet's today; {@code grades} every grade recorded, the one from the
 * start first, then by from-date.
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, String retiredFrom, boolean held, java.util.List<GradeFrom> grades) {

    /** This person with these recorded grades. */
    public PersonResponse withGrades(java.util.List<GradeFrom> grades) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom,
                held, grades);
    }
}

package net.officefloor.hq.app.person;

import java.time.LocalDate;

/**
 * A person on a sheet, as stored, with the version its last edit gave it, how many statements were
 * taken of them, the grade in force on the sheet's today (grade) and every dated grade (grades, oldest first), the date they are retired from (null when not retired), and their holds (oldest first), their own terms in days (null for none), the last statement's due-total (two decimals or n/a) and date (null before any).
 */
public record Person(long id, String sheetId, String name, String grade, long version, int statementCount,
        String statedTotal, LocalDate statementDate, LocalDate retiredFrom,
        java.util.List<PersonHold> holds, java.util.List<PersonGrade> grades, Integer terms) {

    /**
     * The grade in force on the date: the one whose from-date is the latest on or before it, a grade
     * with no from-date applying from the beginning of time; null when none does.
     */
    public static String gradeOn(java.util.List<PersonGrade> grades, LocalDate date) {
        PersonGrade best = null;
        for (PersonGrade g : grades) {
            if (g.from() != null && g.from().isAfter(date)) continue;
            if (best == null || best.from() == null || (g.from() != null && !g.from().isBefore(best.from()))) best = g;
        }
        return best == null ? null : best.grade();
    }

    /** Whether a retirement date is set: the person counts as retired at once, whatever the date. */
    public boolean retired() {
        return retiredFrom != null;
    }

    /** Whether the person has any hold. */
    public boolean held() {
        return !holds.isEmpty();
    }

    /** The person with these holds. */
    public Person withHolds(java.util.List<PersonHold> to) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, to, grades, terms);
    }
}

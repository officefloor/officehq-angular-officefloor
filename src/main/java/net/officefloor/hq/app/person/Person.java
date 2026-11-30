package net.officefloor.hq.app.person;

import java.time.LocalDate;

/**
 * A person on a sheet, as stored, with the version its last edit gave it, how many statements were
 * taken of them, the grade in force on the sheet's today (grade) and every dated grade (grades, oldest first), the date they are retired from (null when not retired), and their holds (oldest first), their past retirements (each from its from-date to the day they were unretired, oldest first), their own terms in days from the beginning of time (terms, null for none) and those in force on the sheet's today (termsNow, null for none), their contact (trimmed and lower-cased; null for none), their tags (sorted and comma separated; null for none), the last statement's due-total (two decimals or n/a) and date (null before any).
 */
public record Person(long id, String sheetId, String name, String grade, long version, int statementCount,
        String statedTotal, LocalDate statementDate, LocalDate retiredFrom,
        java.util.List<PersonHold> holds, java.util.List<PersonGrade> grades, Integer terms, String contact,
        java.util.List<PersonRetirement> retirements, String tags, Integer termsNow) {

    /** A person whose terms in force on the sheet's today are their own terms from the beginning of time. */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            String statedTotal, LocalDate statementDate, LocalDate retiredFrom,
            java.util.List<PersonHold> holds, java.util.List<PersonGrade> grades, Integer terms, String contact,
            java.util.List<PersonRetirement> retirements, String tags) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, grades,
                terms, contact, retirements, tags, terms);
    }

    /** A person with no tags. */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            String statedTotal, LocalDate statementDate, LocalDate retiredFrom,
            java.util.List<PersonHold> holds, java.util.List<PersonGrade> grades, Integer terms, String contact,
            java.util.List<PersonRetirement> retirements) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, grades,
                terms, contact, retirements, null);
    }

    /** A person with no past retirements (they are read separately). */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            String statedTotal, LocalDate statementDate, LocalDate retiredFrom,
            java.util.List<PersonHold> holds, java.util.List<PersonGrade> grades, Integer terms, String contact) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, grades,
                terms, contact, java.util.List.of());
    }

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

    /**
     * The person's own terms in force on the date: those of the dated terms whose from-date is the latest
     * on or before it (null there: none), else their terms from the beginning of time; null for none.
     */
    public static Integer termsOn(Integer undated, java.util.List<PersonTerms> dated, LocalDate date) {
        PersonTerms best = null;
        for (PersonTerms t : dated) {
            if (date != null && t.from().isAfter(date)) continue;
            if (best == null || t.from().isAfter(best.from())) best = t;
        }
        return best == null ? undated : best.terms();
    }

    /** The person with these terms in force on the sheet's today. */
    public Person withTermsNow(Integer to) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, grades, terms, contact, retirements, tags, to);
    }

    /** Whether a retirement date is set: the person counts as retired at once, whatever the date. */
    public boolean retired() {
        return retiredFrom != null;
    }

    /** Whether the person's retirement date is reached on the sheet's today (today on or after it). */
    public boolean retiredOn(LocalDate today) {
        return retiredFrom != null && today != null && !today.isBefore(retiredFrom);
    }

    /**
     * The holds the live totals go by on the sheet's today: their holds, and, once their retirement date
     * is reached, one covering every date (their open and pending claims leave the totals, as a hold's would).
     */
    public java.util.List<PersonHold> liveHolds(LocalDate today) {
        return liveHolds(holds, retiredFrom, today);
    }

    /** The holds with, once the retirement date (null for none) is reached on today, one covering every date. */
    public static java.util.List<PersonHold> liveHolds(java.util.List<PersonHold> holds, LocalDate retiredFrom, LocalDate today) {
        // A hold no longer takes claims out of any total (it only bears on pool cuts); only a reached retirement does.
        if (retiredFrom == null || today == null || today.isBefore(retiredFrom)) return java.util.List.of();
        return java.util.List.of(new PersonHold(LocalDate.MIN, null));
    }

    /** Whether the person has any hold. */
    public boolean held() {
        return !holds.isEmpty();
    }

    /** The person with these holds. */
    public Person withHolds(java.util.List<PersonHold> to) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, to, grades, terms, contact, retirements, tags, termsNow);
    }

    /** The person with these past retirements (oldest first). */
    public Person withRetirements(java.util.List<PersonRetirement> to) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, grades, terms, contact, to, tags, termsNow);
    }
}

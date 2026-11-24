package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;

/** A validated person body: trimmed name, grade, user and the grade's from-date (null when blank) own terms in days (null when blank) and contact (trimmed, lower-cased; null when blank). */
public record PersonInput(String name, String grade, String user, LocalDate gradeFrom, Integer terms, String contact) {

    private static final Set<String> GRADES = Set.of("A", "B", "C");

    /** Validate the body, refusing an empty name, an unknown grade, a from-date that is not a date
     *  or no signed-in user. */
    public static PersonInput of(PersonRequest request) throws InvalidPersonException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String from = request == null || request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (name.isEmpty()) throw new InvalidPersonException("Enter a name.");
        if (name.length() > 200) throw new InvalidPersonException("The name is too long.");
        if (!GRADES.contains(grade)) throw new InvalidPersonException("Choose a grade: A, B or C.");
        LocalDate gradeFrom = null;
        if (!from.isEmpty()) {
            try {
                gradeFrom = LocalDate.parse(from);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter the grade's from-date as yyyy-mm-dd.");
            }
        }
        String t = request == null || request.terms() == null ? "" : request.terms().trim();
        Integer terms = null;
        if (!t.isEmpty()) {
            if (!t.matches("\\d{1,5}")) throw new InvalidPersonException("Enter the terms as a whole number of days.");
            terms = Integer.valueOf(t);
        }
        String c = request == null || request.contact() == null ? "" : request.contact().trim().toLowerCase(java.util.Locale.ROOT);
        if (c.length() > 200) throw new InvalidPersonException("The contact is too long.");
        return new PersonInput(name, grade, user, gradeFrom, terms, c.isEmpty() ? null : c);
    }
}

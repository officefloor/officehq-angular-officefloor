package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;

/** The checks of a person's values, shared by every form that takes them. */
public final class PersonChecks {

    static final Set<String> GRADES = Set.of("A", "B", "C");

    private PersonChecks() {
    }

    /** The refusal of choosing {@code grade} when it is retired on the sheet. */
    public static String retiredGrade(String grade) {
        return "Grade " + grade + " is retired: it cannot be chosen.";
    }

    /** The person's checked values (name trimmed); refuses an empty name or an unknown grade. */
    public static PersonRequest check(PersonRequest request) throws InvalidPersonException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPersonException("Give the person a name.");
        }
        String grade = request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) {
            throw new InvalidPersonException("The grade must be A, B or C.");
        }
        String gradeFrom = request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        LocalDate from = null;
        if (!gradeFrom.isEmpty()) {
            try {
                from = LocalDate.parse(gradeFrom);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The grade's from-date must be a date (yyyy-MM-dd).");
            }
        }
        String terms = request.terms() == null ? "" : request.terms().trim();
        Integer termDays = null;
        if (!terms.isEmpty()) {
            if (!terms.matches("\\d{1,5}")) {
                throw new InvalidPersonException("The terms must be a whole number of days (0 or more), or blank for none.");
            }
            termDays = Integer.valueOf(terms);
        }
        String termsFrom = request.termsFrom() == null ? "" : request.termsFrom().trim();
        LocalDate termsFromDate = null;
        if (!termsFrom.isEmpty()) {
            try {
                termsFromDate = LocalDate.parse(termsFrom);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The terms' from-date must be a date (yyyy-MM-dd).");
            }
        }
        return new PersonRequest(name, grade, request.version(), gradeFrom, from, terms, termDays,
                Person.contactKey(request.contact()),
                net.officefloor.hq.app.claim.ClaimTags.normalise(request.tags()), termsFrom, termsFromDate);
    }
}

package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** The checks of a person's values, shared by every form that takes them. */
public final class PersonChecks {

    /** The refusal of a grade that is not one of the sheet's grades. */
    public static final String UNKNOWN_GRADE = "The grade must be one of the sheet's grades.";

    /** Whether {@code grade} could be a grade (one to three capital letters); the sheet decides whether it is one. */
    static boolean gradeCode(String grade) {
        return net.officefloor.hq.app.sheet.Sheet.isGradeCode(grade);
    }

    /** Refuse {@code grade} when it is not one of the sheet's grades. */
    public static void requireGrade(net.officefloor.hq.app.sheet.Sheet sheet, String grade) throws InvalidPersonException {
        if (!sheet.hasGrade(grade)) {
            throw new InvalidPersonException(UNKNOWN_GRADE);
        }
    }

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
        if (!gradeCode(grade)) {
            throw new InvalidPersonException(UNKNOWN_GRADE);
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

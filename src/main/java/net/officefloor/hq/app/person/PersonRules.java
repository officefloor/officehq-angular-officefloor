package net.officefloor.hq.app.person;

import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;

/** The person form's rules, shared by every way a person is added or changed. */
public final class PersonRules {
    private PersonRules() {
    }

    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final java.time.format.DateTimeFormatter ISO = java.time.format.DateTimeFormatter
            .ofPattern("uuuu-MM-dd").withResolverStyle(java.time.format.ResolverStyle.STRICT);

    /** The person form's rules: the fields once valid, else refused. */
    public static PersonFields check(PersonRequest request) throws InvalidSheetRequestException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a name.");
        }
        if (name.length() > 200) {
            throw new InvalidSheetRequestException("Enter a name of at most 200 characters.");
        }
        String grade = request.grade() == null ? "" : request.grade().trim().toUpperCase();
        if (!GRADES.contains(grade)) {
            throw new InvalidSheetRequestException("Choose a grade of A, B or C.");
        }
        String rawFrom = request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        java.time.LocalDate from = null;
        if (!rawFrom.isEmpty()) {
            try {
                from = java.time.LocalDate.parse(rawFrom, ISO);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a grade from-date as yyyy-mm-dd.");
            }
        }
        String rawTerms = request.terms() == null ? "" : request.terms().trim();
        Integer terms = null;
        if (!rawTerms.isEmpty()) {
            if (!rawTerms.matches("\\d{1,4}")) {
                throw new InvalidSheetRequestException("Enter terms as a whole number of days (0 or more), or leave them blank.");
            }
            terms = Integer.parseInt(rawTerms);
        }
        String rawTermsFrom = request.termsFrom() == null ? "" : request.termsFrom().trim();
        java.time.LocalDate termsFrom = null;
        if (!rawTermsFrom.isEmpty()) {
            try {
                termsFrom = java.time.LocalDate.parse(rawTermsFrom, ISO);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a terms from-date as yyyy-mm-dd.");
            }
        }
        String contact = request.contact() == null ? "" : request.contact().trim().toLowerCase(java.util.Locale.ROOT);
        if (contact.length() > 200) {
            throw new InvalidSheetRequestException("Enter a contact of at most 200 characters.");
        }
        return new PersonFields(name, grade, from, request.version(), terms, contact.isEmpty() ? null : contact,
                net.officefloor.hq.app.claim.ClaimRules.tags(request.tags()), termsFrom);
    }
}

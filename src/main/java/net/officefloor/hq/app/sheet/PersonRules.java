package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Set;

/** The person form's rules for a person's fields, shared by the form and the import of people. */
public final class PersonRules {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private PersonRules() {
    }

    /** The person checked and normalised (name, grade trimmed; terms canonical; contact trimmed, lower-cased). */
    public static PersonRequest check(PersonRequest request) throws InvalidPersonException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (name.isEmpty()) {
            throw new InvalidPersonException("Enter a name");
        }
        if (name.length() > 200) {
            throw new InvalidPersonException("A name must be at most 200 characters");
        }
        if (!GRADES.contains(grade)) {
            throw new InvalidPersonException("Choose a grade of A, B or C");
        }
        String from = request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        if (!from.isEmpty()) {
            try {
                from = LocalDate.parse(from, ISO).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a grade from-date as yyyy-mm-dd");
            }
        }
        String termsFrom = request.termsFrom() == null ? "" : request.termsFrom().trim();
        if (!termsFrom.isEmpty()) {
            try {
                termsFrom = LocalDate.parse(termsFrom, ISO).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a terms from-date as yyyy-mm-dd");
            }
        }
        String terms = request.terms() == null ? "" : request.terms().trim();
        if (!terms.isEmpty()) {
            if (!terms.matches("\\d{1,4}")) {
                throw new InvalidPersonException("Terms must be blank or a whole number of days, 0 to 9999");
            }
            terms = Integer.toString(Integer.parseInt(terms));
        }
        String contact = request.contact() == null ? "" : request.contact().trim().toLowerCase(java.util.Locale.ROOT);
        if (contact.length() > 200) {
            throw new InvalidPersonException("A contact must be at most 200 characters");
        }
        String tags;
        try {
            tags = String.join(",", ClaimRules.tags(request.tags()));
        } catch (InvalidClaimException e) {
            throw new InvalidPersonException(e.getMessage());
        }
        return new PersonRequest(name, grade, request.version(), from, terms, contact, tags, termsFrom);
    }
}

package net.officefloor.hq.app.person;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the person from the body; refuses an empty name, a grade the sheet does not have, or a grade
 * from-date or terms from-date that is not a date (yyyy-mm-dd).
 */
public class ValidatePerson {

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, net.officefloor.hq.app.grade.GradeRepository grades, @RequestBody PersonRequest request,
            Out<PersonRequest> body)
            throws InvalidPersonException {
        body.set(normalize(request, g -> grades.isGrade(sheetId, g)));
    }

    /** Checks a person with the form's rules; gives it back trimmed (terms as a plain number, contact lower-cased). */
    static PersonRequest normalize(PersonRequest request, java.util.function.Predicate<String> isGrade) throws InvalidPersonException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (name.isEmpty()) {
            throw new InvalidPersonException("A name is required.");
        }
        if (!isGrade.test(grade)) {
            throw new InvalidPersonException("The grade must be one of the sheet's grades.");
        }
        String from = request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        if (!from.isEmpty()) {
            try {
                from = java.time.LocalDate.parse(from).toString();
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidPersonException("The grade's from-date must be a date (yyyy-mm-dd).");
            }
        }
        String termsFrom = request.termsFrom() == null ? "" : request.termsFrom().trim();
        if (!termsFrom.isEmpty()) {
            try {
                termsFrom = java.time.LocalDate.parse(termsFrom).toString();
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidPersonException("The terms' from-date must be a date (yyyy-mm-dd).");
            }
        }
        String terms = request.terms() == null ? "" : request.terms().trim();
        if (!terms.isEmpty()) {
            if (!terms.matches("\\d{1,6}")) {
                throw new InvalidPersonException("The terms must be a whole number of days, 0 or more.");
            }
            terms = String.valueOf(Integer.parseInt(terms));
        }
        String contact = request.contact() == null ? "" : request.contact().trim().toLowerCase(java.util.Locale.ROOT);
        // tags: null when not sent (an edit leaves them as they are), else as stored ("" for none)
        String tags = null;
        if (request.tags() != null) {
            String stored = net.officefloor.hq.app.claim.ClaimFieldsCheck.tags(request.tags());
            if (stored != null && stored.length() > 2000) {
                throw new InvalidPersonException("The tags are too long.");
            }
            tags = stored == null ? "" : stored;
        }
        return new PersonRequest(name, grade, request.version(), from, terms, contact, tags, termsFrom);
    }
}

package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import net.officefloor.hq.app.sheet.SheetRepository;

/** The rules a person's add or change must meet: a sheet that exists, someone signed in, a name, a grade, a from-date that is blank or a date. */
public final class PersonRules {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    private PersonRules() {
    }

    public static PersonChange check(String sheetId, PersonRequest request, SheetRepository sheets)
            throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPersonException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPersonException("Sign in first");
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPersonException("A name is required");
        }
        if (name.length() > 200) {
            throw new InvalidPersonException("A name is at most 200 characters");
        }
        String grade = request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) {
            throw new InvalidPersonException("The grade must be A, B or C");
        }
        String raw = request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        LocalDate from = null;
        if (!raw.isEmpty()) {
            if (!raw.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                throw new InvalidPersonException("The grade's from-date must be yyyy-mm-dd");
            }
            try {
                from = LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The grade's from-date must be yyyy-mm-dd");
            }
        }
        String rawTerms = request.terms() == null ? "" : request.terms().trim();
        Integer terms = null;
        if (!rawTerms.isEmpty()) {
            if (!rawTerms.matches("^\\d{1,4}$") || Integer.parseInt(rawTerms) > 3650) {
                throw new InvalidPersonException("The terms must be a whole number of days, 0 to 3650, or blank for none");
            }
            terms = Integer.parseInt(rawTerms);
        }
        String contact = request.contact() == null ? "" : request.contact().trim().toLowerCase(java.util.Locale.ROOT);
        if (contact.length() > 200) {
            throw new InvalidPersonException("A contact is at most 200 characters");
        }
        return new PersonChange(id, request.user().trim(), name, grade, from, request.version(), terms,
                contact.isEmpty() ? null : contact);
    }
}

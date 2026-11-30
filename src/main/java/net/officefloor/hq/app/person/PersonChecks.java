package net.officefloor.hq.app.person;

import java.util.Set;

/** The rules of a person's values, shared by the person form and the quick-add. */
public final class PersonChecks {

    private static final Set<String> GRADES = Set.of("A", "B", "C");

    private PersonChecks() {
    }

    /** The checks of an add or edit of a person, shared with the quick-add: the checked values. */
    public static PersonRequest check(String sheetId, PersonRequest request, PersonRepository repository)
            throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String name = request == null || request.name() == null ? "" : request.name().strip();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (name.isBlank()) {
            throw new InvalidPersonException("Enter a name.");
        }
        if (name.length() > 200) {
            throw new InvalidPersonException("A name can be at most 200 characters.");
        }
        if (!GRADES.contains(grade)) {
            throw new InvalidPersonException("Choose a grade of A, B or C.");
        }
        String from = request == null || request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        if (!from.isEmpty()) {
            try {
                from = java.time.LocalDate.parse(from).toString();
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidPersonException("Enter the from-date as yyyy-mm-dd.");
            }
        }
        String terms = request == null || request.terms() == null ? "" : request.terms().trim();
        if (!terms.isEmpty()) {
            if (!terms.matches("\\d{1,4}")) {
                throw new InvalidPersonException("Enter terms of 0 or more whole days, or leave them blank.");
            }
            terms = String.valueOf(Integer.parseInt(terms));
        }
        String termsFrom = request == null || request.termsFrom() == null ? "" : request.termsFrom().trim();
        if (!termsFrom.isEmpty()) {
            try {
                termsFrom = java.time.LocalDate.parse(termsFrom).toString();
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidPersonException("Enter the terms from-date as yyyy-mm-dd.");
            }
        }
        String contact = request == null || request.contact() == null ? "" : request.contact().strip().toLowerCase(java.util.Locale.ROOT);
        if (contact.length() > 200) {
            throw new InvalidPersonException("A contact can be at most 200 characters.");
        }
        String tags = request == null || request.tags() == null ? null
                : java.util.Objects.requireNonNullElse(net.officefloor.hq.app.claim.Tags.normalise(request.tags()), "");
        if (tags != null && tags.length() > 2000) {
            throw new InvalidPersonException("Tags can be at most 2000 characters.");
        }
        return new PersonRequest(by, name, grade, request == null ? null : request.version(), from, terms, contact, tags, termsFrom);
    }

    /**
     * Refuses a retired grade: it cannot be chosen for a new person or in an edit. A person already on
     * it (their grade in force, {@code kept}) keeps it when the edit leaves it as it was with no from-date.
     */
    public static void refuseRetired(String sheetId, PersonRequest checked, String kept, PersonRepository repository)
            throws InvalidPersonException {
        String grade = checked.grade();
        boolean undated = checked.gradeFrom() == null || checked.gradeFrom().isEmpty();
        if (undated && grade.equals(kept)) return;
        if (repository.gradeRetired(sheetId.trim(), grade)) {
            throw new InvalidPersonException("Grade " + grade + " is retired: choose another grade.");
        }
    }
}

package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** Checks a person's fields; a refusal throws and nothing is written. */
final class People {

    private People() {
    }

    /** The name without surrounding spaces; refused when blank. */
    static String name(PersonRequest request) throws InvalidSheetException {
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A name is required.");
        }
        if (name.length() > 500) {
            throw new InvalidSheetException("A name must be at most 500 characters.");
        }
        return name;
    }

    static boolean isGrade(SheetStore store, String id, String grade) {
        return store.isGrade(id, grade);
    }

    static String grade(PersonRequest request, SheetStore store, String id) throws InvalidSheetException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!store.isGrade(id, grade)) {
            throw new InvalidSheetException("The grade must be one of the sheet's grades.");
        }
        return grade;
    }

    /** The date the grade applies from; null when blank (the sheet's today). */
    static LocalDate gradeFrom(PersonRequest request) throws InvalidSheetException {
        String text = request == null || request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The grade's from-date must be a date (yyyy-mm-dd).");
        }
    }

    /** The date the terms apply from; null when blank (from the beginning of time). */
    static LocalDate termsFrom(PersonRequest request) throws InvalidSheetException {
        String text = request == null || request.termsFrom() == null ? "" : request.termsFrom().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The terms' from-date must be a date (yyyy-mm-dd).");
        }
    }

    /**
     * The person's tags: split on commas, each trimmed and lower-cased, blanks and repeats dropped, sorted; null
     * when the request gives no tags field.
     */
    static java.util.List<String> tags(PersonRequest request) throws InvalidSheetException {
        return Claims.parseTags(request == null ? null : request.tags());
    }

    /** The person's contact without surrounding spaces, lower-cased; null when blank (none). */
    static String contact(PersonRequest request) throws InvalidSheetException {
        String text = request == null || request.contact() == null ? "" : request.contact().strip();
        if (text.isEmpty()) {
            return null;
        }
        if (text.length() > 500) {
            throw new InvalidSheetException("A contact must be at most 500 characters.");
        }
        return text.toLowerCase(java.util.Locale.ROOT);
    }

    /** The person's own terms (whole days, 0 or more); null when blank (none). */
    static Integer terms(PersonRequest request) throws InvalidSheetException {
        String text = request == null || request.terms() == null ? "" : request.terms().trim();
        if (text.isEmpty()) {
            return null;
        }
        if (!text.matches("\\d{1,4}")) {
            throw new InvalidSheetException("The terms must be a whole number of days, 0 or more, or blank.");
        }
        return Integer.parseInt(text);
    }
}

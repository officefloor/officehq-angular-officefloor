package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.InvalidSheetException;

/** Checks a person's fields; a refused field writes nothing. */
public final class PersonFields {
    private PersonFields() {
    }

    public static String name(PersonRequest request) throws InvalidSheetException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) throw new InvalidSheetException("Enter a name.");
        if (name.length() > 200) throw new InvalidSheetException("The name is too long.");
        return name;
    }

    /** Refuses a name already used by another person on the sheet (ignoring case). */
    public static void unique(PersonRepository people, String sheetId, String name, Long exceptId)
            throws InvalidSheetException {
        if (people.nameTaken(sheetId, name, exceptId))
            throw new InvalidSheetException("The name " + name + " is already in use.");
        if (people.treeNameTaken(sheetId, name))
            throw new InvalidSheetException("The name " + name + " is already in use on a sheet of this sheet's tree.");
    }

    /** The grade, which must be one of the sheet's grades ({@code known}). */
    public static String grade(PersonRequest request, java.util.Collection<String> known) throws InvalidSheetException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!known.contains(grade)) throw new InvalidSheetException("Choose one of the sheet's grades: " + String.join(", ", known) + ".");
        return grade;
    }

    /** The person's own terms in days, or null when left blank. */
    public static Integer terms(PersonRequest request) throws InvalidSheetException {
        String raw = request == null || request.terms() == null ? "" : request.terms().trim();
        if (raw.isEmpty()) return null;
        if (!raw.matches("\\d{1,4}")) throw new InvalidSheetException("Enter the terms as a whole number of days, or leave them blank.");
        return Integer.parseInt(raw);
    }

    /** The contact, trimmed and lower-cased, or null when left blank. */
    public static String contact(PersonRequest request) throws InvalidSheetException {
        String raw = request == null || request.contact() == null ? "" : request.contact().trim();
        if (raw.isEmpty()) return null;
        if (raw.length() > 200) throw new InvalidSheetException("The contact is too long.");
        return raw.toLowerCase(java.util.Locale.ROOT);
    }

    /** Refuses a contact already used by another person on the sheet. */
    public static void uniqueContact(PersonRepository people, String sheetId, String contact, Long exceptId)
            throws InvalidSheetException {
        if (contact != null && people.contactTaken(sheetId, contact, exceptId))
            throw new InvalidSheetException("The contact " + contact + " is already in use.");
    }

    /** The date the grade applies from, or null when left blank. */
    public static LocalDate gradeFrom(PersonRequest request) throws InvalidSheetException {
        return date(request == null ? null : request.gradeFrom());
    }

    /** The date the terms apply from, or null when left blank (from the beginning of time). */
    public static LocalDate termsFrom(PersonRequest request) throws InvalidSheetException {
        return date(request == null ? null : request.termsFrom());
    }

    private static LocalDate date(String value) throws InvalidSheetException {
        String raw = value == null ? "" : value.trim();
        if (raw.isEmpty()) return null;
        if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new InvalidSheetException("Enter the from-date as yyyy-mm-dd.");
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a real from-date.");
        }
    }
}

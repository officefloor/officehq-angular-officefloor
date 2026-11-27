package net.officefloor.hq.app.person;

import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetException;

/** Checks a person's fields; a refused field writes nothing. */
public final class PersonFields {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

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
    }

    public static String grade(PersonRequest request) throws InvalidSheetException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) throw new InvalidSheetException("Choose a grade: A, B or C.");
        return grade;
    }
}

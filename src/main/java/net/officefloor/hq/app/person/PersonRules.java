package net.officefloor.hq.app.person;

import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;

/** The person form's rules, shared by every way a person is added or changed. */
public final class PersonRules {
    private PersonRules() {
    }

    private static final Set<String> GRADES = Set.of("A", "B", "C");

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
        return new PersonFields(name, grade, request.version());
    }
}

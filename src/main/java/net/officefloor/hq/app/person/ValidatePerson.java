package net.officefloor.hq.app.person;

import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a person's fields before anything is written. */
public class ValidatePerson {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void validate(@RequestBody PersonRequest request, Out<PersonFields> fields)
            throws InvalidSheetRequestException {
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
        fields.set(new PersonFields(name, grade, request.version()));
    }
}

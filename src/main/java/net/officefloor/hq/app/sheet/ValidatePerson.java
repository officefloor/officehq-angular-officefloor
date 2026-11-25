package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a person: a name is required (stored trimmed; unique on the sheet ignoring case, checked when stored) and the grade is A, B or C. */
public class ValidatePerson {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void validate(@RequestBody PersonRequest request, Out<PersonRequest> person) throws InvalidPersonException {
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
        person.set(new PersonRequest(name, grade, request.version()));
    }
}

package net.officefloor.hq.app.person;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add or edit of a person before anything is written: a loaded sheet, a signed-in user,
 * a name that is not blank (stored without surrounding spaces) and a grade of A, B or C. Publishes the request for the later steps.
 */
public class ValidatePerson {

    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request,
            PersonRepository repository, Out<PersonRequest> body) throws InvalidPersonException {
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
        body.set(new PersonRequest(by, name, grade, request.version()));
    }
}

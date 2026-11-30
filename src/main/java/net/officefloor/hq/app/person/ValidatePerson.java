package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePerson {
    static final Set<String> GRADES = Set.of("A", "B", "C");

    public void validate(@RequestBody @Valid PersonRequest request, Out<PersonRequest> body)
            throws InvalidPersonException {
        if (request.name() == null || request.name().trim().isEmpty()) {
            throw new InvalidPersonException("A person needs a name.");
        }
        if (request.grade() == null || !GRADES.contains(request.grade())) {
            throw new InvalidPersonException("The grade must be A, B or C.");
        }
        String from = request.gradeFrom() == null || request.gradeFrom().isBlank() ? null : request.gradeFrom().trim();
        if (from != null) {
            try {
                from = LocalDate.parse(from).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The grade's from-date must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new PersonRequest(request.user(), request.name().trim(), request.grade(), request.version(), from));
    }
}

package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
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
        body.set(new PersonRequest(request.user(), request.name().trim(), request.grade(), request.version()));
    }
}

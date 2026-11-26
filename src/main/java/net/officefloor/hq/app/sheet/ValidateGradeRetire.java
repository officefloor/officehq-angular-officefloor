package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a grade to retire: one of A, B or C. */
public class ValidateGradeRetire {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void validate(@RequestBody GradeRetireRequest request, Out<ValidGradeRetire> retire)
            throws InvalidGradeException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) {
            throw new InvalidGradeException("Choose a grade of A, B or C");
        }
        retire.set(new ValidGradeRetire(grade));
    }
}

package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the grade to retire, trimmed; refuses anything but A, B or C. */
public class ValidateGradeRetire {
    static final List<String> GRADES = List.of("A", "B", "C");

    public void validate(@RequestBody(required = false) GradeRequest request, Out<ValidGrade> body)
            throws InvalidGradeException {
        String g = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(g)) throw new InvalidGradeException("The grade must be A, B or C.");
        body.set(new ValidGrade(g));
    }
}

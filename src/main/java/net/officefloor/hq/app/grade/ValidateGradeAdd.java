package net.officefloor.hq.app.grade;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the grade to add, trimmed; refuses anything but a code of one to three capital letters. */
public class ValidateGradeAdd {
    public void validate(@RequestBody(required = false) GradeRequest request, Out<ValidGrade> body)
            throws InvalidGradeException {
        String g = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!GradeRepository.CODE.matcher(g).matches()) {
            throw new InvalidGradeException("A grade must be one to three capital letters.");
        }
        body.set(new ValidGrade(g));
    }
}

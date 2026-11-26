package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a grade to add: trimmed, a code of one to three capital letters. */
public class ValidateGradeAdd {
    public void validate(@RequestBody GradeAddRequest request, Out<ValidGradeAdd> add) throws InvalidGradeException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!grade.matches("[A-Z]{1,3}")) {
            throw new InvalidGradeException("A grade is a code of one to three capital letters");
        }
        add.set(new ValidGradeAdd(grade));
    }
}

package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the grade to retire, trimmed; refuses anything but one of the sheet's grades. */
public class ValidateGradeRetire {

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, GradeRepository grades, @RequestBody(required = false) GradeRequest request, Out<ValidGrade> body)
            throws InvalidGradeException {
        String g = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!grades.isGrade(sheetId, g)) throw new InvalidGradeException("The grade must be one of the sheet's grades.");
        body.set(new ValidGrade(g));
    }
}

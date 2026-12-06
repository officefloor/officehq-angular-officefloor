package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads a row's grade save from the body; refuses a grade the sheet does not have. */
public class ValidateInlineGrade {
    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, net.officefloor.hq.app.grade.GradeRepository grades, @RequestBody InlineGradeRequest request, Out<InlineGradeRequest> body)
            throws InvalidPersonException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!grades.isGrade(sheetId, grade)) {
            throw new InvalidPersonException("The grade must be one of the sheet's grades.");
        }
        body.set(new InlineGradeRequest(grade));
    }
}

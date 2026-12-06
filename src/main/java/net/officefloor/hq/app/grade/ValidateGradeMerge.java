package net.officefloor.hq.app.grade;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the grades to merge, trimmed; refuses anything but the sheet's grades, and the same grade twice. */
public class ValidateGradeMerge {
    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, GradeRepository grades, @RequestBody(required = false) GradeMergeRequest request, Out<ValidGradeMerge> body)
            throws InvalidGradeException {
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        if (!grades.isGrade(sheetId, from) || !grades.isGrade(sheetId, into)) {
            throw new InvalidGradeException("The grades must be grades of the sheet.");
        }
        if (from.equals(into)) {
            throw new InvalidGradeException("A grade cannot be merged into itself.");
        }
        body.set(new ValidGradeMerge(from, into));
    }
}

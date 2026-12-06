package net.officefloor.hq.app.grade;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the grades to merge, trimmed; refuses anything but A, B or C, and the same grade twice. */
public class ValidateGradeMerge {
    public void validate(@RequestBody(required = false) GradeMergeRequest request, Out<ValidGradeMerge> body)
            throws InvalidGradeException {
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        if (!ValidateGradeRetire.GRADES.contains(from) || !ValidateGradeRetire.GRADES.contains(into)) {
            throw new InvalidGradeException("The grades must be A, B or C.");
        }
        if (from.equals(into)) {
            throw new InvalidGradeException("A grade cannot be merged into itself.");
        }
        body.set(new ValidGradeMerge(from, into));
    }
}

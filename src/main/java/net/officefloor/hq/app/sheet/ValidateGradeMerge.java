package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a grade merge: both grades are A, B or C, and they differ. */
public class ValidateGradeMerge {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void validate(@RequestBody GradeMergeRequest request, Out<GradeMergeRequest> body)
            throws InvalidGradeException {
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        if (!GRADES.contains(from) || !GRADES.contains(into)) {
            throw new InvalidGradeException("Choose grades of A, B or C");
        }
        if (from.equals(into)) {
            throw new InvalidGradeException("A grade cannot be merged into itself");
        }
        body.set(new GradeMergeRequest(from, into));
    }
}

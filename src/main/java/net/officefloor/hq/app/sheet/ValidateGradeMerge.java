package net.officefloor.hq.app.sheet;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a grade merge: both grades are grades of the sheet, and they differ. */
public class ValidateGradeMerge {

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, @RequestBody GradeMergeRequest request,
            SheetRepository repository, Out<GradeMergeRequest> body)
            throws InvalidGradeException {
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        List<String> grades = repository.sheetGrades(sheetId);
        if (!grades.contains(from) || !grades.contains(into)) {
            throw new InvalidGradeException("Choose two of the sheet's grades");
        }
        if (from.equals(into)) {
            throw new InvalidGradeException("A grade cannot be merged into itself");
        }
        body.set(new GradeMergeRequest(from, into));
    }
}

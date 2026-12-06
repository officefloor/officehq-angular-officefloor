package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the bulk grade from the body; refuses a grade the sheet does not have, or a from-date that is not a date
 * (yyyy-mm-dd). No ids: none selected.
 */
public class ValidateBulkGrade {
    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, net.officefloor.hq.app.grade.GradeRepository grades, @RequestBody BulkGradeRequest request, Out<BulkGradeRequest> body)
            throws InvalidPersonException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!grades.isGrade(sheetId, grade)) {
            throw new InvalidPersonException("The grade must be one of the sheet's grades.");
        }
        String from = request.from() == null ? "" : request.from().trim();
        if (!from.isEmpty()) {
            try {
                from = java.time.LocalDate.parse(from).toString();
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidPersonException("The grade's from-date must be a date (yyyy-mm-dd).");
            }
        }
        List<String> ids = request.ids() == null ? List.of() : request.ids();
        body.set(new BulkGradeRequest(ids, grade, from));
    }
}

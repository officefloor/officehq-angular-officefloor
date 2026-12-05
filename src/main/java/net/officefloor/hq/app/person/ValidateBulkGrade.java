package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the bulk grade from the body; refuses a grade other than A, B or C, or a from-date that is not a date
 * (yyyy-mm-dd). No ids: none selected.
 */
public class ValidateBulkGrade {
    public void validate(@RequestBody BulkGradeRequest request, Out<BulkGradeRequest> body)
            throws InvalidPersonException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!ValidatePerson.GRADES.contains(grade)) {
            throw new InvalidPersonException("The grade must be A, B or C.");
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

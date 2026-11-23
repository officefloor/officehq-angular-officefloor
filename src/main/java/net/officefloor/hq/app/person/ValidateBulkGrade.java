package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the selected people, the grade and its from-date; refuse an empty selection, an unknown grade
 *  or a from-date that is not a date before anything is loaded. */
public class ValidateBulkGrade {

    public void validate(@RequestBody BulkGradeRequest request, Out<BulkGradeRequest> selected)
            throws InvalidPersonException {
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.personIds() != null) {
            for (Long id : request.personIds()) {
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select the people to grade.");
        }
        String grade = request.grade() == null ? "" : request.grade().trim();
        if (!PersonChecks.GRADES.contains(grade)) {
            throw new InvalidPersonException("The grade must be A, B or C.");
        }
        String from = request.from() == null ? "" : request.from().trim();
        LocalDate fromDate = null;
        if (!from.isEmpty()) {
            try {
                fromDate = LocalDate.parse(from);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The grade's from-date must be a date (yyyy-MM-dd).");
            }
        }
        selected.set(new BulkGradeRequest(ids.stream().toList(), grade, from, fromDate));
    }
}

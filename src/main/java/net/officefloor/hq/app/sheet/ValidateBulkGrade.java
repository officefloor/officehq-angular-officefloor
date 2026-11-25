package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a bulk grade: at least one person selected, the grade is A, B or C and the from-date, when given, a date. */
public class ValidateBulkGrade {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody BulkGradeRequest request, Out<BulkGradeRequest> body) throws InvalidPersonException {
        List<Long> ids = new ArrayList<>();
        if (request != null && request.personIds() != null) {
            request.personIds().stream().filter(p -> p != null).forEach(ids::add);
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select at least one person");
        }
        String grade = request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) {
            throw new InvalidPersonException("Choose a grade of A, B or C");
        }
        String from = request.from() == null ? "" : request.from().trim();
        if (!from.isEmpty()) {
            try {
                from = LocalDate.parse(from, ISO).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a grade from-date as yyyy-mm-dd");
            }
        }
        body.set(new BulkGradeRequest(ids, grade, from));
    }
}

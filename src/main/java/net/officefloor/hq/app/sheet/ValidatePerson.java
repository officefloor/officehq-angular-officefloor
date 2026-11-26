package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a person: a name is required (stored trimmed; unique on the sheet ignoring case, checked when stored) the grade is A, B or C, the grade's from-date, when given, is a date, and the terms, when given, a whole number of days 0 to 9999. */
public class ValidatePerson {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody PersonRequest request, Out<PersonRequest> person) throws InvalidPersonException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (name.isEmpty()) {
            throw new InvalidPersonException("Enter a name");
        }
        if (name.length() > 200) {
            throw new InvalidPersonException("A name must be at most 200 characters");
        }
        if (!GRADES.contains(grade)) {
            throw new InvalidPersonException("Choose a grade of A, B or C");
        }
        String from = request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        if (!from.isEmpty()) {
            try {
                from = LocalDate.parse(from, ISO).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a grade from-date as yyyy-mm-dd");
            }
        }
        String terms = request.terms() == null ? "" : request.terms().trim();
        if (!terms.isEmpty()) {
            if (!terms.matches("\\d{1,4}")) {
                throw new InvalidPersonException("Terms must be blank or a whole number of days, 0 to 9999");
            }
            terms = Integer.toString(Integer.parseInt(terms));
        }
        String contact = request.contact() == null ? "" : request.contact().trim().toLowerCase(java.util.Locale.ROOT);
        if (contact.length() > 200) {
            throw new InvalidPersonException("A contact must be at most 200 characters");
        }
        person.set(new PersonRequest(name, grade, request.version(), from, terms, contact));
    }
}

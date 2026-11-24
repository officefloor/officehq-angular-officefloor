package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the pasted text and check every line by the person form's rules before anything is loaded or
 *  written: a line is {@code name,grade,terms,contact}, the last two may be absent or blank. Blank lines
 *  are skipped; a name or contact repeated within the paste is refused, as is a paste with no line. */
public class ValidateImportPeople {

    public void validate(@RequestBody ImportPeopleRequest request, Out<ImportedPeople> imported)
            throws InvalidPersonException {
        String text = request == null || request.text() == null ? "" : request.text();
        List<ImportedPeople.Line> lines = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] fields = line.split(",", 4);
            String rawGrade = fields.length > 1 ? fields[1] : "";
            boolean gradeBlank = rawGrade.trim().isEmpty();
            PersonRequest person;
            try {
                person = PersonChecks.check(new PersonRequest(fields[0], gradeBlank ? "A" : rawGrade, null,
                        "", null, fields.length > 2 ? fields[2] : "", null, fields.length > 3 ? fields[3] : null, null, null, null));
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException("Line " + number + ": " + e.getMessage());
            }
            if (!names.add(Person.nameKey(person.name()))) {
                throw new InvalidPersonException("Line " + number + ": " + person.name() + " is already in this paste.");
            }
            if (person.contact() != null && !contacts.add(person.contact())) {
                throw new InvalidPersonException("Line " + number + ": the contact " + person.contact()
                        + " is already in this paste.");
            }
            lines.add(new ImportedPeople.Line(number, person, gradeBlank));
        }
        if (lines.isEmpty()) {
            throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact.");
        }
        imported.set(new ImportedPeople(List.copyOf(lines)));
    }
}

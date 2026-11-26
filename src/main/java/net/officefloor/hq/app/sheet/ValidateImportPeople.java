package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates an import of people: each non-blank line is {@code name,grade,terms,contact} (terms and contact may be
 * blank or absent; a blank or absent grade takes the sheet's default grade, A unless set), passing exactly the person form's rules; a name (ignoring case) or a contact used twice in the
 * import is refused. At least one line is required.
 */
public class ValidateImportPeople {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ImportPeopleRequest request,
            SheetRepository repository, Out<ValidImport> people) throws InvalidPersonException {
        String defaultGrade = repository.defaultGradeForNew(sheetId); // a blank grade takes the sheet's default grade (A when it is retired)
        List<String> grades = repository.sheetGrades(sheetId);
        String text = request == null || request.text() == null ? "" : request.text();
        List<PersonRequest> lines = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            String[] f = line.split(",", 4);
            String where = "Line " + (i + 1) + ": ";
            PersonRequest person;
            try {
                person = PersonRules.check(new PersonRequest(f[0], f.length > 1 && !f[1].isBlank() ? f[1] : defaultGrade, null, null,
                        f.length > 2 ? f[2] : null, f.length > 3 ? f[3] : null, null, null), grades);
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException(where + e.getMessage());
            }
            if (!names.add(person.name().toLowerCase(Locale.ROOT))) {
                throw new InvalidPersonException(where + "The name " + person.name() + " is used more than once");
            }
            if (!person.contact().isEmpty() && !contacts.add(person.contact())) {
                throw new InvalidPersonException(where + "The contact " + person.contact() + " is used more than once");
            }
            lines.add(person);
        }
        if (lines.isEmpty()) {
            throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact");
        }
        people.set(new ValidImport(lines));
    }
}

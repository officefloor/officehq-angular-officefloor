package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks every non-blank line by the person form's rules; a name (ignoring case and surrounding spaces) or a
 * contact repeated within the paste refuses it.
 */
public class ValidateImportPeople {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, net.officefloor.hq.app.grade.GradeRepository grades,
            @RequestBody @Valid ImportPeopleRequest request, Out<ValidImportPeople> body)
            throws InvalidPersonException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String user = request.user().trim();
        String text = request.text() == null ? "" : request.text();
        List<String> sheetGrades = grades.grades(sheetId);
        String defaultGrade = viewerSettings.defaultGrade(sheetId.trim());
        String[] raw = text.split("\\r?\\n|\\r", -1);
        List<PersonRequest> people = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].trim().isEmpty()) {
                continue;
            }
            int n = i + 1;
            String[] f = raw[i].split(",", -1);
            if (f.length < 2 || f.length > 4) {
                throw refused(n, "a line needs name,grade,terms,contact.");
            }
            PersonRequest person;
            try {
                person = ValidatePerson.check(new PersonRequest(user, f[0], f[1].trim().isEmpty() ? defaultGrade : f[1].trim(), null, null,
                        f.length > 2 ? f[2] : null, f.length > 3 ? f[3] : null, null), sheetGrades);
            } catch (InvalidPersonException e) {
                throw refused(n, e.getMessage());
            }
            if (!names.add(person.name().toLowerCase(Locale.ROOT))) {
                throw refused(n, "the name " + person.name() + " is repeated in the paste.");
            }
            if (person.contact() != null && !contacts.add(person.contact())) {
                throw refused(n, "the contact " + person.contact() + " is repeated in the paste.");
            }
            people.add(person);
        }
        if (people.isEmpty()) {
            throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact.");
        }
        body.set(new ValidImportPeople(user, List.copyOf(people)));
    }

    static InvalidPersonException refused(int line, String message) {
        return new InvalidPersonException("Line " + line + ": " + message);
    }
}

package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Checks every imported line (name,grade,terms,contact; blank lines are skipped) with exactly the person form's
 * rules: a name, one of the sheet's grades (blank: the sheet's default grade, else A; a retired grade is refused unless it is the grade an updated person already has), terms a whole number of days, and a contact not used by anyone else on the sheet.
 * A line whose name matches a person on the sheet (by name or alias, as names are compared) updates that person;
 * any other line adds one, so its name must not be used as a name or alias on the sheet's tree. A name (or person)
 * or contact given twice in the import is refused too.
 * Throws on the first line that fails, so nothing is added; otherwise publishes the checked people.
 */
public class CheckPeopleImport {
    public void check(@Val PeopleImportRequest request, @Val Sheet sheet, PersonRepository repository,
            SheetRepository sheets, net.officefloor.hq.app.setting.SettingsRepository settings,
            Out<ImportedPeople> checked, net.officefloor.hq.app.grade.GradeRepository grades) throws InvalidPersonException {
        java.time.LocalDate today = sheets.today(sheet.id());
        List<ImportedPeople.Line> people = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        String defaultGrade = settings.defaultGradeOrA(sheet.id());
        String[] raw = request.text().split("\\r?\\n", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) continue;
            String at = "Line " + (i + 1) + ": ";
            String[] f = line.split(",", 4);
            if (f.length < 2) {
                throw new InvalidPersonException(at + "give name,grade,terms,contact.");
            }
            PersonRequest person;
            Person existing;
            try {
                person = ValidatePerson.normalize(new PersonRequest(f[0], f[1].isBlank() ? defaultGrade : f[1], null, "",
                        f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : "", null, ""),
                        g -> grades.isGrade(sheet.id(), g));
                existing = repository.findByName(sheet.id(), person.name());
                if (existing == null) {
                    DuplicatePersonNameCheck.check(repository, sheet.id(), person.name(), null);
                    DuplicatePersonNameCheck.checkTree(repository, sheets, sheet.id(), person.name(), null);
                }
                if (existing == null || !person.grade().equals(existing.gradeOn(today))) {
                    net.officefloor.hq.app.grade.RetiredGradeCheck.check(grades, sheet.id(), person.grade());
                }
                DuplicatePersonNameCheck.checkContact(repository, sheet.id(), person.contactValue(),
                        existing == null ? null : existing.id());
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException(at + e.getMessage());
            }
            boolean fresh = names.add(person.name().toLowerCase(Locale.ROOT));
            if (existing != null) {
                fresh = names.add("#" + existing.id()) && fresh;
            }
            if (!fresh) {
                throw new InvalidPersonException(at + "the name \"" + person.name() + "\" is given twice in this import.");
            }
            String contact = person.contactValue();
            if (contact != null && !contacts.add(contact)) {
                throw new InvalidPersonException(at + "the contact \"" + contact + "\" is given twice in this import.");
            }
            people.add(new ImportedPeople.Line(existing, person));
        }
        if (people.isEmpty()) {
            throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact.");
        }
        checked.set(new ImportedPeople(people));
    }
}

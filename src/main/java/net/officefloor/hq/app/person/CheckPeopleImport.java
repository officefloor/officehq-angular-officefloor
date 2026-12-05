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
 * rules: a name, a grade A, B or C, terms a whole number of days, a name not used as a name or alias on the sheet or
 * its tree, and a contact not used on the sheet; a name or contact given twice in the import is refused too.
 * Throws on the first line that fails, so nothing is added; otherwise publishes the checked people.
 */
public class CheckPeopleImport {
    public void check(@Val PeopleImportRequest request, @Val Sheet sheet, PersonRepository repository,
            SheetRepository sheets, Out<ImportedPeople> checked) throws InvalidPersonException {
        List<PersonRequest> people = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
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
            try {
                person = ValidatePerson.normalize(new PersonRequest(f[0], f[1], null, "",
                        f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : ""));
                DuplicatePersonNameCheck.check(repository, sheet.id(), person.name(), null);
                DuplicatePersonNameCheck.checkTree(repository, sheets, sheet.id(), person.name(), null);
                DuplicatePersonNameCheck.checkContact(repository, sheet.id(), person.contactValue(), null);
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException(at + e.getMessage());
            }
            if (!names.add(person.name().toLowerCase(Locale.ROOT))) {
                throw new InvalidPersonException(at + "the name \"" + person.name() + "\" is given twice in this import.");
            }
            String contact = person.contactValue();
            if (contact != null && !contacts.add(contact)) {
                throw new InvalidPersonException(at + "the contact \"" + contact + "\" is given twice in this import.");
            }
            people.add(person);
        }
        if (people.isEmpty()) {
            throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact.");
        }
        checked.set(new ImportedPeople(people));
    }
}

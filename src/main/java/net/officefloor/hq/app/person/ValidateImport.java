package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks every line of an import before anything is written, by exactly the person form's rules
 * (name, grade, terms, contact; a name or contact already used on the sheet or its tree). A line is
 * name,grade,terms,contact; the last two may be absent or blank. Blank lines are skipped. A name or
 * contact repeated within the paste refuses the whole import. A line whose name is the name or an alias
 * of a person on the sheet (as names are compared) updates that person, by the person form's edit rules;
 * two lines naming the same person refuse the import.
 */
public class ValidateImport {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ImportRequest request,
            net.officefloor.hq.app.setting.SettingRepository viewerRoles, PersonRepository repository,
            Out<ValidImport> body) throws InvalidPersonException {
        String user = request == null ? null : request.user();
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, user, InvalidPersonException::new);
        String text = request == null || request.text() == null ? "" : request.text();
        String id = sheetId == null ? "" : sheetId.trim();
        List<ImportLine> people = new ArrayList<>();
        Set<Long> updated = new HashSet<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        boolean locked = false;
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            String at = "Line " + (i + 1) + ": ";
            String[] f = raw[i].split(",", 4);
            String grade = f.length > 1 ? f[1] : "";
            if (grade.isBlank()) { // a blank grade takes the sheet's default, falling back to A when it is retired
                grade = viewerRoles.defaultGrade(id);
                if (repository.gradeRetired(id, grade)) grade = "A";
            }
            PersonRequest line = new PersonRequest(user, f[0], grade, null, "",
                    f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : "");
            PersonRequest checked;
            try {
                checked = PersonChecks.check(id, line, repository);
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException(at + e.getMessage());
            }
            if (!locked) {
                repository.lockTree(id); // names and aliases are checked one change after the other
                locked = true;
            }
            // a line whose name is a person's name or alias on the sheet updates that person
            Person match = repository.findByName(id, checked.name()).orElse(null);
            // a retired grade cannot be chosen; a person already on it keeps it
            try {
                PersonChecks.refuseRetired(id, checked, match == null ? null : match.grade(), repository);
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException(at + e.getMessage());
            }
            if (match != null) {
                if (!names.add(checked.name().toLowerCase(Locale.ROOT)) || !updated.add(match.id())
                        || repository.takenInTree(id, match.name(), match.id())) {
                    throw new InvalidPersonException(at + PersonNames.TAKEN);
                }
                // as the form's edit: a person whose alias clashes elsewhere in the tree is refused
                for (String alias : repository.aliases(id, match.id())) {
                    if (repository.treeTaken(id, alias, null, null)) {
                        throw new InvalidPersonException(at + "The alias " + alias
                                + " is already in use on another sheet of this sheet's tree.");
                    }
                }
                if (!checked.contact().isEmpty() && (!contacts.add(checked.contact())
                        || repository.contactTaken(id, checked.contact(), match.id()))) {
                    throw new InvalidPersonException(at + PersonNames.CONTACT_TAKEN);
                }
                people.add(new ImportLine(checked, match.id()));
                continue;
            }
            if (!names.add(checked.name().toLowerCase(Locale.ROOT))
                    || repository.takenInTree(id, checked.name(), null)) {
                throw new InvalidPersonException(at + PersonNames.TAKEN);
            }
            if (!checked.contact().isEmpty() && (!contacts.add(checked.contact())
                    || repository.contactTaken(id, checked.contact(), null))) {
                throw new InvalidPersonException(at + PersonNames.CONTACT_TAKEN);
            }
            people.add(new ImportLine(checked, null));
        }
        if (people.isEmpty()) {
            throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact.");
        }
        body.set(new ValidImport(id, user == null ? null : user.trim(), List.copyOf(people)));
    }
}

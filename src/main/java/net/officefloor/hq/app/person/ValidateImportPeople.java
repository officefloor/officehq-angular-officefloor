package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and check pasted lines of name,grade,terms,contact (the last two may be absent or blank), each
 * by the person form's rules (a blank or absent grade is the sheet's default grade); a name or contact repeated within the paste is refused. Blank lines are
 * skipped; a paste with no line is refused.
 */
public class ValidateImportPeople {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ImportPeopleRequest request, SettingsRepository settings,
            SheetRepository sheets, PersonRepository repository, Out<ImportPeopleChange> out) throws InvalidPersonException {
        String user = request == null ? null : request.user();
        if (settings.isViewer(sheetId, user)) {
            throw new InvalidPersonException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String text = request == null || request.text() == null ? "" : request.text();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        List<PersonChange> people = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] f = raw[i].split(",", -1);
            if (f.length > 4) {
                throw new InvalidPersonException("Line " + number + ": give name,grade,terms,contact");
            }
            PersonChange change;
            try {
                change = PersonRules.check(sheetId, new PersonRequest(user, f[0], f.length > 1 && !f[1].isBlank() ? f[1] : settings.defaultGrade(sheetId), "", null,
                        f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : "", null), sheets);
                // a retired grade is refused, unless the line leaves a person on the sheet on it as they are
                PersonChange checked = change;
                boolean kept = repository.findByNameOrAlias(checked.sheetId(), checked.name())
                        .map(p -> checked.grade().equals(p.grade())).orElse(false);
                if (!kept) {
                    PersonRules.refuseRetired(checked.sheetId(), checked.grade(), settings);
                }
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException("Line " + number + ": " + e.getMessage());
            }
            if (!names.add(NameTree.key(change.name()))) {
                throw new InvalidPersonException("Line " + number + ": the name " + change.name() + " is given twice in the paste");
            }
            if (change.contact() != null && !contacts.add(change.contact())) {
                throw new InvalidPersonException("Line " + number + ": the contact " + change.contact() + " is given twice in the paste");
            }
            people.add(change);
        }
        if (people.isEmpty()) {
            throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact");
        }
        out.set(new ImportPeopleChange(List.copyOf(people)));
    }
}

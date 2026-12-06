package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * The steward who made the last merge into the person undoes it on the same sheet-today it was made: the merged
 * person is back at the end of the list with the claims that came from them (as they are now) and their own aliases,
 * which leave the other's; patron, pool and other changes stay. Refused, changing nothing, for a user who is not a
 * steward or did not make that merge, a person with no merge to undo (none made, or the last one already undone),
 * any other sheet-today, or when the merged person's name is now taken on the sheet.
 */
public class UndoPersonMerge {
    public PersonMergeUndone apply(@Val Person person, HttpServletRequest http, SettingsRepository settings,
            SheetRepository sheets, PersonRepository repository, PersonMergeRepository merges)
            throws InvalidPersonException {
        String user = AuditLine.user(http);
        String sheet = person.sheetId();
        if (!"steward".equals(settings.role(sheet, user))) {
            throw new InvalidPersonException("Only a steward can undo a merge.");
        }
        PersonMergeRepository.Merge merge = merges.last(sheet, person.id());
        if (merge == null || merge.undone()) {
            throw new InvalidPersonException(person.name() + " has no merge to undo.");
        }
        if (!merge.byUser().equals(user)) {
            throw new InvalidPersonException("Only " + merge.byUser() + ", who made the merge, can undo it.");
        }
        if (merge.madeOn() == null || !merge.madeOn().equals(sheets.today(sheet))) {
            throw new InvalidPersonException("A merge can be undone only on the day it was made ("
                    + merge.madeOn() + ").");
        }
        String name = merges.keptName(merge.id());
        if (name == null || merges.personExists(merge.fromId())) {
            throw new InvalidPersonException(person.name() + " has no merge to undo.");
        }
        if (repository.find(sheet, person.id()) == null) {
            throw new InvalidPersonException(person.name() + " has no merge to undo.");
        }
        repository.lock(person.id());
        if (merges.nameTaken(merge, name)) {
            throw new InvalidPersonException("The name \"" + name + "\" is now in use on this sheet.");
        }
        merges.undo(merge);
        return new PersonMergeUndone(repository.find(sheet, merge.fromId()), repository.find(sheet, person.id()));
    }
}

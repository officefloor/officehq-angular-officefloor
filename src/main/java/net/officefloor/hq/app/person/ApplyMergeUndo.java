package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The steward who made the last merge into a person undoes it on the sheet's today it was made: the merged person is
 * back at the end of the list with the claims that came from them (as they are now) and their own aliases, which
 * leave the other's; patron and pool changes stay. Refused for a person with no merge to undo, anyone else, any later
 * (or earlier) day, and when the merged person's name is now held by someone else.
 */
public class ApplyMergeUndo {
    public void apply(@PathVariable("personId") String personId, @Val MergeUndoChange change, PersonRepository people,
            SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, Out<Person> personOut)
            throws PersonNotFoundException, InvalidPersonException {
        String sheetId = change.sheetId();
        long id = parse(personId);
        if (id < 0) throw new PersonNotFoundException(personId);
        Person into = people.find(sheetId, id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (settings.roleOf(sheetId, change.user()) != Role.STEWARD) {
            throw new InvalidPersonException("Only a steward may undo a merge");
        }
        PersonRepository.MergeEntry entry = people.lastMergeInto(sheetId, id).orElse(null);
        if (entry == null || entry.undone()) {
            throw new InvalidPersonException(into.name() + " has no merge to undo");
        }
        if (!entry.byUser().equals(change.user())) {
            throw new InvalidPersonException("Only " + entry.byUser() + ", who made the merge, may undo it");
        }
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        if (!entry.mergedOn().equals(today)) {
            throw new InvalidPersonException("A merge can be undone only on the day it was made (" + entry.mergedOn() + ")");
        }
        if (people.nameTaken(sheetId, entry.fromName(), PersonRepository.NO_PERSON)) {
            throw new InvalidPersonException(entry.fromName() + " is already a person on this sheet");
        }
        Rollup.Snapshot before = rollup.snapshot(sheetId);
        people.undoMerge(sheetId, id, entry);
        audit.record("PERSON_MERGE_UNDONE sheet=" + sheetId + " by=" + change.user() + " name=" + entry.fromName()
                + " from=" + into.name());
        rollup.record(sheetId, change.user(), before);
        personOut.set(people.find(sheetId, id).orElseThrow());
    }

    private static long parse(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}

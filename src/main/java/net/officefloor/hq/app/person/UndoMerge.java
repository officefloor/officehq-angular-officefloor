package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Undo the last merge into a person: only the steward who made it, on the sheet-today it was made, and only while it
 * is the last merge into them and not yet undone. The merged person is back at the end of the list with the claims
 * that came from them (numbers and status as they are now) and their own aliases; patron and pool changes stay.
 * PERSON_MERGE_UNDONE is written, then the rollup of the figures that moved.
 */
public class UndoMerge {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val MergeUndoRequest request, SheetRepository sheets, PersonRepository people, SettingsRepository settings,
            Audit audit, Rollup rollup, Out<PersonResponse> restored)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, request.user()))) {
            throw new InvalidPersonException("Only a steward can undo a merge.");
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse into = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        PersonRepository.LastMerge m = people.lastMergeInto(id, pid).orElse(null);
        if (m == null || m.undone() || m.parkSheet() == null || m.fromName() == null) {
            throw new InvalidPersonException(into.name() + " has no merge to undo.");
        }
        if (!m.byUser().equals(request.user())) {
            throw new InvalidPersonException("Only " + m.byUser() + ", who made the merge, can undo it.");
        }
        if (!m.madeOn().equals(today)) {
            throw new InvalidPersonException("A merge can only be undone on the day it was made.");
        }
        if (people.lock(id, m.fromId())) {
            throw new InvalidPersonException(into.name() + " has no merge to undo.");
        }
        if (people.nameTaken(id, m.fromName())) {
            throw new InvalidPersonException("Another person is now named " + m.fromName() + ".");
        }
        Rollup.Snapshot before = rollup.take(id);
        people.undoMerge(id, pid, m);
        audit.change("PERSON_MERGE_UNDONE", id, request.user(), "name=" + m.fromName(), "from=" + into.name());
        rollup.record(id, request.user(), before);
        restored.set(people.find(id, pid).orElseThrow());
    }
}

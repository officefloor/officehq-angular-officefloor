package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/merge-undo: the steward who made the last merge into
 *  the person undoes it on the same sheet-today: the merged person is back at the end of the list with
 *  the claims that came from them and their own aliases (patron and pool changes stay), and the sheet
 *  writes PERSON_MERGE_UNDONE. Responds with the person restored. */
public class UndoMerge {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody MergeUndoRequest request, SheetStore sheets, PersonStore store, Audit audit,
            SettingsStore roles, Rollup rollup, ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(roles.role(sheet, user)))
            throw new InvalidPersonException("Only a steward can undo a merge.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person into = store.find(sheet, id);
        if (into == null) throw new InvalidPersonException("No such person on this sheet.");
        PersonStore.LastMerge last = store.lastMergeInto(sheet, id);
        if (last == null || last.undone() || store.find(sheet, last.fromId()) != null)
            throw new InvalidPersonException("There is no merge into this person to undo.");
        if (!last.mergedBy().equals(user))
            throw new InvalidPersonException("Only the steward who made the merge can undo it.");
        if (!last.mergedOn().equals(today))
            throw new InvalidPersonException("A merge can be undone only on the day it was made.");
        if (store.nameTaken(sheet, last.fromName(), store.mergeNameAlias(last.id())))
            throw new InvalidPersonException("That name is now in use on this sheet.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        try {
            store.undoMerge(sheet, last.id());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(PersonStore.CONTACT_IN_USE);
        }
        audit.change("PERSON_MERGE_UNDONE", sheet, user, "name=" + last.fromName(), "from=" + into.name());
        rollup.audit(sheet, user, before);
        response.send(store.find(sheet, last.fromId()));
    }
}

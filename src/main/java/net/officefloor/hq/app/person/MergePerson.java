package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/merge: a steward merges the person into another
 *  person on the sheet (neither retired) and gets back the person merged into. */
public class MergePerson {
    public void merge(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody MergeRequest request, SheetStore sheets, PersonStore store, Audit audit,
            SettingsStore roles, Rollup rollup, ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(roles.role(sheet, user)))
            throw new InvalidPersonException("Only a steward can merge people.");
        if (sheets.today(sheet) == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person from = store.find(sheet, id);
        if (from == null) throw new InvalidPersonException("No such person on this sheet.");
        if (request.intoId() == null) throw new InvalidPersonException("Choose the person to merge into.");
        Person into = store.find(sheet, request.intoId());
        if (into == null) throw new InvalidPersonException("Choose a person on this sheet.");
        if (into.id() == from.id()) throw new InvalidPersonException("A person cannot be merged into themselves.");
        if (from.retiredFrom() != null || into.retiredFrom() != null)
            throw new InvalidPersonException("A retired person cannot be merged.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        store.merge(sheet, from.id(), into.id(), user, sheets.today(sheet));
        audit.change("PERSON_MERGED", sheet, user, "from=" + from.name(), "into=" + into.name());
        rollup.audit(sheet, user, before);
        response.send(store.find(sheet, into.id()));
    }
}

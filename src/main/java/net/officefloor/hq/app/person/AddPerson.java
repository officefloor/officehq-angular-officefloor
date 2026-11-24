package net.officefloor.hq.app.person;

import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people: add a person to the sheet and return them. */
public class AddPerson {
    public void create(@PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request,
            SheetStore sheets, PersonStore store, Audit audit, Rollup rollup, SettingsStore roles, ObjectResponse<Person> response)
            throws InvalidPersonException {
        PersonInput in = PersonInput.of(request);
        String id = sheetId == null ? "" : sheetId.trim();
        if (sheets.today(id) == null) throw new InvalidPersonException("Load the sheet first.");
        if (roles.viewer(id, in.user())) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(id)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        Rollup.Snapshot before = rollup.snapshot(id);
        Person saved = store.add(id, in);
        java.util.List<String> fields = new java.util.ArrayList<>(
                java.util.List.of("name=" + saved.name(), "grade=" + saved.grade()));
        if (saved.terms() != null) fields.add("terms=" + saved.terms());
        if (in.contact() != null) fields.add("contact=" + in.contact());
        audit.change("PERSON_ADDED", id, in.user(), fields.toArray(String[]::new));
        rollup.audit(id, in.user(), before);
        response.send(saved);
    }
}

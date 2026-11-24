package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people: add a person to the sheet and return them. */
public class AddPerson {
    public void create(@PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request,
            SheetStore sheets, PersonStore store, Audit audit, ObjectResponse<Person> response)
            throws InvalidPersonException {
        PersonInput in = PersonInput.of(request);
        String id = sheetId == null ? "" : sheetId.trim();
        if (sheets.today(id) == null) throw new InvalidPersonException("Load the sheet first.");
        Person saved = store.add(id, in);
        audit.change("PERSON_ADDED", id, in.user(), "name=" + saved.name(), "grade=" + saved.grade());
        response.send(saved);
    }
}

package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}: change a person's name and grade. */
public class EditPerson {
    public void edit(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PersonRequest request, PersonStore store, Audit audit, ObjectResponse<Person> response)
            throws InvalidPersonException {
        PersonInput in = PersonInput.of(request);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        String sheet = sheetId == null ? "" : sheetId.trim();
        Person saved = store.update(sheet, id, in);
        if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
        audit.change("PERSON_EDITED", sheet, in.user(), "name=" + saved.name(), "grade=" + saved.grade());
        response.send(saved);
    }
}

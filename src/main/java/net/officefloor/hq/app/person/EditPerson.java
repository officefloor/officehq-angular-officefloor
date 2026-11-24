package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}: change a person's name and grade, refused when the
 *  person was saved by someone else since the editor loaded the version it sends. */
public class EditPerson {
    public void edit(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PersonRequest request, PersonStore store, Audit audit, Rollup rollup, ObjectResponse<Person> response)
            throws InvalidPersonException, PersonConflictException {
        PersonInput in = PersonInput.of(request);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        if (request.version() == null) throw new InvalidPersonException("Open the person's editor first.");
        String sheet = sheetId == null ? "" : sheetId.trim();
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person saved = store.update(sheet, id, request.version(), in);
        if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
        audit.change("PERSON_EDITED", sheet, in.user(), "name=" + saved.name(), "grade=" + saved.grade());
        rollup.audit(sheet, in.user(), before);
        response.send(saved);
    }
}

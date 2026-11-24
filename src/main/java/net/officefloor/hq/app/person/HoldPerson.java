package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}/hold: toggle the person's hold (held when not, released
 *  when held) and return them. */
public class HoldPerson {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody HoldRequest request, SheetStore sheets, PersonStore store, Audit audit, Rollup rollup,
            ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (sheets.today(sheet) == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person current = store.find(sheet, id);
        if (current == null) throw new InvalidPersonException("No such person on this sheet.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person saved = store.setHeld(sheet, id, !current.held());
        if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
        audit.change(saved.held() ? "PERSON_HELD" : "PERSON_RELEASED", sheet, user, "name=" + saved.name());
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}

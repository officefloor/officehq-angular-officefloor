package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}/unretire: unretire a retired person on the sheet's
 *  today, keeping the retirement as a past one, and return them. Anyone not retired is refused. */
public class UnretirePerson {
    public void unretire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody UnretireRequest request, SheetStore sheets, PersonStore store, Audit audit,
            SettingsStore roles, Rollup rollup, ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person person = store.find(sheet, id);
        if (person == null) throw new InvalidPersonException("No such person on this sheet.");
        if (person.retiredFrom() == null) throw new InvalidPersonException("This person is not retired.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person saved = store.unretire(sheet, id, today, user);
        if (saved == null) throw new InvalidPersonException("This person is not retired.");
        audit.change("PERSON_UNRETIRED", sheet, user, "name=" + saved.name(), "on=" + today);
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}

package net.officefloor.hq.app.person;

import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/patrons: name another person on the sheet as the
 *  person's patron (not themselves, not one already named) and return the person. */
public class AddPatron {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PatronRequest request, SheetStore sheets, PersonStore store, Audit audit,
            SettingsStore roles, ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        if (sheets.today(sheet) == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person person = store.find(sheet, id);
        if (person == null) throw new InvalidPersonException("No such person on this sheet.");
        if (request.patronId() == null) throw new InvalidPersonException("Choose a patron.");
        Person patron = store.find(sheet, request.patronId());
        if (patron == null) throw new InvalidPersonException("Choose a patron on this sheet.");
        if (patron.id() == person.id()) throw new InvalidPersonException("A person cannot be their own patron.");
        if (person.patrons().contains(patron.id()))
            throw new InvalidPersonException(patron.name() + " is already a patron of " + person.name() + ".");
        Person saved = store.addPatron(sheet, person.id(), patron.id(), user);
        audit.change("PATRON_ADDED", sheet, user, "name=" + saved.name(), "patron=" + patron.name());
        response.send(saved);
    }
}

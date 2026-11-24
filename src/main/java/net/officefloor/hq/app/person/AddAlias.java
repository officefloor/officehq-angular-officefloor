package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/aliases: add an alias to the person (trimmed, not
 *  blank, equal to no name or alias on the sheet as names are compared) and return the person. */
public class AddAlias {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody AliasRequest request, SheetStore sheets, PersonStore store, Audit audit,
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
        String alias = request.alias() == null ? "" : request.alias().trim();
        if (alias.isEmpty()) throw new InvalidPersonException("Enter an alias.");
        if (alias.length() > 200) throw new InvalidPersonException("An alias is at most 200 characters.");
        Person saved = store.addAlias(sheet, person.id(), alias, user);
        audit.change("PERSON_ALIAS_ADDED", sheet, user, "name=" + saved.name(), "alias=" + alias);
        response.send(saved);
    }
}

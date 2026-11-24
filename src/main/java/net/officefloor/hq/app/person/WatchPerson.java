package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}/watch: start or stop watching the person as the
 *  signed-in user, and return the ids of the people the user now watches. Watching a person already
 *  watched (or unwatching one not watched) changes nothing and writes nothing. */
public class WatchPerson {
    public void watch(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody WatchRequest request, PersonStore people, WatchStore store, net.officefloor.hq.app.settings.SettingsStore roles, Audit audit,
            ObjectResponse<List<Long>> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (request.on() == null) throw new InvalidPersonException("Say whether to watch the person.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person person = people.find(sheet, id);
        if (person == null) throw new InvalidPersonException("No such person on this sheet.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(net.officefloor.hq.app.settings.Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(net.officefloor.hq.app.settings.Role.ARCHIVED_REFUSED);
        if (request.on()) {
            if (store.watch(sheet, id, user)) audit.change("PERSON_WATCHED", sheet, user, "name=" + person.name());
        } else {
            if (store.unwatch(sheet, id, user)) audit.change("PERSON_UNWATCHED", sheet, user, "name=" + person.name());
        }
        response.send(store.watchedBy(sheet, user));
    }
}

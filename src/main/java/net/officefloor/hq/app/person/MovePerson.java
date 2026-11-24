package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/move: swap the person with the one above or below in
 *  the list and return the sheet's people in their new order. The top row cannot move up nor the
 *  bottom row down; such a move is refused, writing nothing. */
public class MovePerson {
    public void move(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody MoveRequest request, PersonStore people, SettingsStore roles, Audit audit,
            ObjectResponse<List<Person>> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        String direction = request.direction() == null ? "" : request.direction().trim();
        if (!direction.equals("up") && !direction.equals("down"))
            throw new InvalidPersonException("Say whether to move the person up or down.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person person = people.find(sheet, id);
        if (person == null) throw new InvalidPersonException("No such person on this sheet.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        boolean up = direction.equals("up");
        int position = people.move(sheet, id, up);
        if (position < 0)
            throw new InvalidPersonException(up ? "The top row cannot move up." : "The bottom row cannot move down.");
        audit.change("PERSON_MOVED", sheet, user, "name=" + person.name(), "position=" + position);
        response.send(people.list(sheet));
    }
}

package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Swaps the person with the one above (up) or below (down) them in the list and audits PERSON_MOVED name= position=
 * (their new position, counting from 1); refused (nothing written) for the top row moving up or the bottom row down.
 */
public class MovePerson {
    public void apply(@RequestBody(required = false) MoveRequest body, @Val Person person,
            HttpServletRequest request, PersonRepository repository, Audit audit) throws InvalidPersonException {
        String direction = body == null || body.direction() == null ? "" : body.direction().trim().toLowerCase();
        boolean up;
        if (direction.equals("up")) up = true;
        else if (direction.equals("down")) up = false;
        else throw new InvalidPersonException("A person can only be moved up or down.");
        int position = repository.move(person.sheetId(), person.id(), up);
        if (position < 0) {
            throw new InvalidPersonException(up ? "The top person cannot move up." : "The bottom person cannot move down.");
        }
        audit.record(AuditLine.of("PERSON_MOVED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "position=" + position));
    }
}

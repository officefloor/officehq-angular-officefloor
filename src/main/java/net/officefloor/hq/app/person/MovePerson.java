package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Move a person one place up or down the sheet's list, swapping them with the person above or below. The top
 * person cannot move up nor the bottom one down. Responds with the sheet's people in their new order.
 */
public class MovePerson {
    public void move(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val MoveRequest request, PersonRepository people, Audit audit, Out<MovedResponse> moved)
            throws PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        List<Long> order = people.order(id);
        int at = order.indexOf(pid);
        boolean up = request.direction().equals("up");
        int to = up ? at - 1 : at + 1;
        if (to < 0) {
            throw new InvalidPersonException("The top person cannot move up.");
        }
        if (to >= order.size()) {
            throw new InvalidPersonException("The bottom person cannot move down.");
        }
        people.swapPositions(id, pid, order.get(to));
        String name = people.name(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        audit.change("PERSON_MOVED", id, request.user(), "name=" + name, "position=" + (to + 1));
        moved.set(new MovedResponse(people.list(id)));
    }
}

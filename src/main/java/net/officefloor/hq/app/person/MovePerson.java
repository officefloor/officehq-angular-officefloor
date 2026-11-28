package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Move a person up or down the sheet's list, swapping them with the person listed above or below. The
 * top person cannot move up nor the bottom person down. Audits PERSON_MOVED with the person's new
 * position (counting from 1). A refused move writes nothing. Responds with the person moved.
 */
public class MovePerson {
    public void move(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody MoveRequest request, PersonRepository people, SettingRepository settings, Audit audit,
            ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        String direction = request == null ? null : request.direction();
        int step;
        if ("up".equals(direction)) step = -1;
        else if ("down".equals(direction)) step = 1;
        else throw new InvalidSheetException("Choose up or down.");
        List<Long> order = people.order(id);
        int at = order.indexOf(pid);
        int to = at + step;
        if (to < 0) throw new InvalidSheetException(person.name() + " is at the top of the list and cannot move up.");
        if (to >= order.size())
            throw new InvalidSheetException(person.name() + " is at the bottom of the list and cannot move down.");
        people.swap(id, pid, order.get(to));
        audit.record("PERSON_MOVED sheet=" + id + " by=" + by + " name=" + person.name() + " position=" + (to + 1));
        response.send(people.find(id, pid));
    }
}

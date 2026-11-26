package net.officefloor.hq.app.sheet;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Moves a person of the sheet up or down the list, swapping them with the person above or below (PERSON_MOVED with
 * their new position, counting from 1), and publishes the sheet. The top person cannot move up nor the bottom one
 * down.
 */
public class ApplyMovePerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody MoveRequest request, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user,
            SheetAudit audit, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        String direction = request == null || request.direction() == null ? "" : request.direction().trim();
        int step;
        if ("up".equals(direction)) {
            step = -1;
        } else if ("down".equals(direction)) {
            step = 1;
        } else {
            throw new InvalidPersonException("Move a person up or down");
        }
        if (repository.today(id) == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockPerson(id, pid);
        List<Long> order = repository.personOrder(id);
        int at = order.indexOf(pid);
        int to = at + step;
        if (to < 0) {
            throw new InvalidPersonException("The first person cannot move up");
        }
        if (to >= order.size()) {
            throw new InvalidPersonException("The last person cannot move down");
        }
        long other = order.get(to);
        repository.lockPerson(id, other);
        repository.swapPositions(id, pid, other);
        audit.personMoved(id, user, repository.personName(id, pid), to + 1);
        sheet.set(repository.find(id));
    }
}

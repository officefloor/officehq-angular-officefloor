package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Puts a person of the sheet on hold, or takes them off it, and publishes the sheet. Refused when they already are
 * as asked (someone else changed it meanwhile). While held, their OPEN claims count in no live total.
 */
public class ApplyHold {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidHold hold, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException,
            InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockPerson(id, pid);
        if (repository.held(id, pid) == hold.held()) {
            throw new InvalidPersonException(hold.held() ? "This person is already on hold"
                    : "This person is not on hold");
        }
        Sheet before = repository.find(id);
        repository.setHeld(id, pid, hold.held());
        String name = repository.personName(id, pid);
        if (hold.held()) {
            audit.personHeld(id, user, name);
        } else {
            audit.personReleased(id, user, name);
        }
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}

package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Put a person on hold, or take them off it when held. While held their open claims count in no
 * live total; the figures that move are rolled up after the change's own audit line.
 */
public class TogglePersonHold {
    public void toggle(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val HoldRequest request, SheetRepository sheets, PersonRepository people, Audit audit, Rollup rollup,
            Out<PersonResponse> person) throws SheetNotFoundException, PersonNotFoundException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse current = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        Rollup.Snapshot before = rollup.take(id);
        boolean held = !current.held();
        people.setHeld(id, pid, held);
        audit.change(held ? "PERSON_HELD" : "PERSON_RELEASED", id, request.user(), "name=" + current.name());
        rollup.record(id, request.user(), before);
        person.set(people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId)));
    }
}

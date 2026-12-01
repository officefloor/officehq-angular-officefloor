package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Unretire a retired person on the sheet's today: they are no longer retired, and the retirement is kept as a
 * past one from its from-date to today (no claim can be dated inside it). Anyone not retired is refused. Their
 * open, unbound claims are back in the live totals; the figures that moved are recorded.
 */
public class UnretirePerson {
    public void unretire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidRetire request, SheetRepository sheets, PersonRepository people, Audit audit, Rollup rollup,
            Out<PersonResponse> person) throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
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
        if (current.retiredFrom() == null) {
            throw new InvalidPersonException(current.name() + " is not retired.");
        }
        Rollup.Snapshot before = rollup.take(id);
        people.unretire(id, pid, today);
        audit.change("PERSON_UNRETIRED", id, request.user(), "name=" + current.name(), "on=" + today);
        rollup.record(id, request.user(), before);
        person.set(people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId)));
    }
}

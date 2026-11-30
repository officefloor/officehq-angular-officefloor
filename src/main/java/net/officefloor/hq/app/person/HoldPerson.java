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
 * Add a hold on a person from a date (the sheet's today when none is given) to an optional to-date. Their
 * open claims dated within it, and not bound by a statement, count in no live total; the figures that
 * move are rolled up after the change's own audit line. A hold ends on its to-date.
 */
public class HoldPerson {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidHold request, SheetRepository sheets, PersonRepository people, Audit audit, Rollup rollup,
            Out<PersonResponse> person) throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        LocalDate from = request.from() == null ? today : request.from();
        if (request.to() != null && request.to().isBefore(from)) {
            throw new InvalidPersonException("The hold's to-date must not be before its from-date.");
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse current = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        Rollup.Snapshot before = rollup.take(id);
        people.addHold(id, pid, from, request.to());
        audit.change("PERSON_HELD", id, request.user(), "name=" + current.name(), "from=" + from);
        rollup.record(id, request.user(), before);
        person.set(people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId)));
    }
}

package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the hold to each selected person, in list order (the order they were added), exactly as the row's hold
 * would: a PERSON_HELD line and the rollup lines for the figures that moved. Every selected person must be on the
 * sheet, and the to-date not before the from-date, else nothing is written.
 */
public class ApplyBulkHold {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidBulkHold request, PersonRepository people,
            SheetRepository sheets, Audit audit, Rollup rollup, Out<BulkHoldResponse> result)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        if (request.personIds().isEmpty()) {
            result.set(new BulkHoldResponse(0, List.of()));
            return;
        }
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        LocalDate from = request.from() == null ? today : request.from();
        if (request.to() != null && request.to().isBefore(from)) {
            throw new InvalidPersonException("The hold's to-date must not be before its from-date.");
        }
        for (Long pid : request.personIds()) {
            if (!people.lock(id, pid)) {
                throw new PersonNotFoundException(id, String.valueOf(pid));
            }
        }
        List<PersonResponse> selected = people.list(id).stream()
                .filter(p -> request.personIds().contains(p.id())).toList();
        List<PersonResponse> held = new ArrayList<>();
        for (PersonResponse current : selected) {
            long pid = current.id();
            Rollup.Snapshot before = rollup.take(id);
            people.addHold(id, pid, from, request.to());
            audit.change("PERSON_HELD", id, request.user(), "name=" + current.name(), "from=" + from);
            rollup.record(id, request.user(), before);
            held.add(people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, String.valueOf(pid))));
        }
        result.set(new BulkHoldResponse(held.size(), held));
    }
}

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
 * Retires each selected person, in list order, from the date exactly as the row's retire would: a
 * PERSON_RETIRED line and the rollup lines for the figures that moved. Every selected person must be on
 * the sheet, else nothing is written.
 */
public class ApplyBulkRetire {
    public void apply(@PathVariable("sheetId") String sheetId, @Val BulkRetireRequest request, PersonRepository people,
            SheetRepository sheets, Audit audit, Rollup rollup, Out<BulkRetireResponse> result)
            throws PersonNotFoundException, SheetNotFoundException {
        String id = sheetId.trim();
        for (Long pid : request.personIds()) {
            if (!people.lock(id, pid)) {
                throw new PersonNotFoundException(id, String.valueOf(pid));
            }
        }
        List<PersonResponse> retired = new ArrayList<>();
        if (request.personIds().isEmpty()) {
            result.set(new BulkRetireResponse(0, retired));
            return;
        }
        LocalDate from = request.from() != null ? LocalDate.parse(request.from())
                : sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        List<PersonResponse> selected = people.list(id).stream()
                .filter(p -> request.personIds().contains(p.id())).toList();
        for (PersonResponse stored : selected) {
            long pid = stored.id();
            Rollup.Snapshot before = rollup.take(id);
            if (!people.retire(id, pid, from)) {
                throw new PersonNotFoundException(id, String.valueOf(pid));
            }
            PersonResponse now = people.find(id, pid)
                    .orElseThrow(() -> new PersonNotFoundException(id, String.valueOf(pid)));
            audit.change("PERSON_RETIRED", id, request.user(), "name=" + now.name(), "from=" + from);
            rollup.record(id, request.user(), before);
            retired.add(now);
        }
        result.set(new BulkRetireResponse(retired.size(), retired));
    }
}

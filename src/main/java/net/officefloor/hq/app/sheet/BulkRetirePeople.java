package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Retire the selected people from a date (blank = the sheet's today) together. They are taken in list order, and
 * each is retired exactly as the row's retire does, with the same PERSON_RETIRED and rollup lines. No selection
 * or a bad date is refused, writing nothing. A viewer retires no one (writing nothing). Responds with the sheet
 * and how many people were retired.
 */
public class BulkRetirePeople {
    public void retire(@PathVariable("sheetId") String sheetId, @RequestBody BulkRetireRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<BulkRetireResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Archives.refuse(id, store);
        Set<Long> selected = new HashSet<>();
        if (request != null && request.personIds() != null) {
            for (Long pid : request.personIds()) {
                if (pid != null) {
                    selected.add(pid);
                }
            }
        }
        if (selected.isEmpty()) {
            throw new InvalidSheetException("Select the people to retire.");
        }
        String text = request.date() == null ? "" : request.date().trim();
        LocalDate parsed;
        try {
            parsed = text.isEmpty() ? null : LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The retirement date must be a date (yyyy-mm-dd).");
        }
        store.ensure(id);
        if (Viewers.is(id, user, store)) {
            // a viewer may not retire anyone: each selected person is left as they are and none is counted
            response.send(new BulkRetireResponse(SheetResponse.of(id, store), 0));
            return;
        }
        LocalDate from = parsed == null ? store.today(id) : parsed;
        int retired = 0;
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            if (!selected.contains(p.id())) {
                continue;
            }
            Rollup before = Rollup.of(id, store);
            if (!store.retirePerson(id, p.id(), from)) {
                continue;
            }
            retired++;
            audit.record(AuditLines.line("PERSON_RETIRED", id, user, "name=" + store.personName(id, p.id()),
                    "from=" + from));
            Rollup.record(before, id, user, store, audit);
        }
        response.send(new BulkRetireResponse(SheetResponse.of(id, store), retired));
    }
}

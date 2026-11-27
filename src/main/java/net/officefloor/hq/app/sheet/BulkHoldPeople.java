package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Put the selected people on hold together from a date (blank = the sheet's today) to an optional to-date.
 * They are taken in list order, and each is held exactly as the row's hold would hold them, with the same
 * PERSON_HELD and rollup lines. No selection, a bad date or a to-date before the from-date is refused, writing
 * nothing. A viewer holds no one (writing nothing). Responds with the sheet and how many people were held.
 */
public class BulkHoldPeople {
    public void hold(@PathVariable("sheetId") String sheetId, @RequestBody BulkHoldRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<BulkHoldResponse> response) throws InvalidSheetException {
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
            throw new InvalidSheetException("Select the people to hold.");
        }
        LocalDate fromDate = HoldPerson.date(request.from(), "The hold's from-date");
        LocalDate toDate = HoldPerson.date(request.to(), "The hold's to-date");
        store.ensure(id);
        LocalDate from = fromDate == null ? store.today(id) : fromDate;
        if (toDate != null && toDate.isBefore(from)) {
            throw new InvalidSheetException("The hold's to-date must not be before its from-date.");
        }
        if (Viewers.is(id, user, store)) {
            // a viewer may not hold anyone: each selected person is left as they are and none is counted
            response.send(new BulkHoldResponse(SheetResponse.of(id, store), 0));
            return;
        }
        int held = 0;
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            if (!selected.contains(p.id())) {
                continue;
            }
            Rollup before = Rollup.of(id, store);
            if (!store.addHold(id, p.id(), from, toDate)) {
                continue;
            }
            held++;
            audit.record(AuditLines.line("PERSON_HELD", id, user, "name=" + store.personName(id, p.id()),
                    "from=" + from));
            Rollup.record(before, id, user, store, audit);
        }
        response.send(new BulkHoldResponse(SheetResponse.of(id, store), held));
    }
}

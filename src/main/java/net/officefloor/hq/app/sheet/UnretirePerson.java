package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Unretire a retired person on the sheet's today: they are no longer retired, and their retirement is kept as a past
 * retirement from the date they were retired from to the sheet's today. An unknown person, or one not retired, is
 * refused and nothing changes.
 */
public class UnretirePerson {
    public void unretire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        store.ensure(id);
        if (!store.hasPerson(id, pid)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        Rollup before = Rollup.of(id, store);
        LocalDate on = store.today(id);
        if (!store.unretirePerson(id, pid, on)) {
            throw new InvalidSheetException("The person is not retired.");
        }
        audit.record(AuditLines.line("PERSON_UNRETIRED", id, user, "name=" + store.personName(id, pid),
                "on=" + on));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}

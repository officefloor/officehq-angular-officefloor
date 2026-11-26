package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Put a person on hold, or take them off hold when they are held. An unknown person is refused and nothing
 * changes.
 */
public class HoldPerson {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long pid = Claims.id(personId, "No such person on this sheet.");
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        Boolean held = store.toggleHold(id, pid);
        if (held == null) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        audit.record(AuditLines.line(held ? "PERSON_HELD" : "PERSON_RELEASED", id, user,
                "name=" + store.personName(id, pid)));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}

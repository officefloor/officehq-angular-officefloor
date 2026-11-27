package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Take a person's statement: record their due-total now and bind each of their counting claims to the
 * figure it has now (releasing the others). An unknown person is refused and nothing changes.
 */
public class TakeStatement {
    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        SheetStore.Statement s = store.takeStatement(id, pid);
        if (s == null) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        audit.record(AuditLines.line("STATEMENT", id, user, "name=" + s.name(),
                "due-total=" + (s.dueTotal() == null ? "n/a" : s.dueTotal()), "claims=" + s.claims()));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}

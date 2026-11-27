package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Cancel a person's last statement: the claims it bound become live again (a figure bound by a statement
 * before it is not restored), their statement count goes down by one and they show the statement before it
 * (or none). Only a steward may; anyone else, an unknown person or a person with no statement is refused and
 * nothing changes.
 */
public class CancelStatement {
    public void cancel(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        store.ensure(id);
        String by = user == null ? "" : user.strip();
        if (!"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward may cancel a statement.");
        }
        Rollup before = Rollup.of(id, store);
        SheetStore.CancelledStatement s = store.cancelStatement(id, pid);
        if (s == null) {
            throw new InvalidSheetException("This person has no statement to cancel.");
        }
        audit.record(AuditLines.line("STATEMENT_CANCELLED", id, user, "name=" + s.name(),
                "due-total=" + (s.dueTotal() == null ? "n/a" : s.dueTotal())));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}

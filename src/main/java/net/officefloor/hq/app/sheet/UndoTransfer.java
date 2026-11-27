package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward undoes the transfer that brought a person to this sheet, on the same sheet-today they arrived: the person
 * is transferred back to the sheet they came from by exactly the transfer rules and lines, and this sheet then writes
 * PERSON_TRANSFER_UNDONE name= to=, followed by its rollup lines against the sheet as it stood before the undo.
 * Refused, changing nothing, when the user is not a steward, the person is not on the sheet, did not arrive by
 * transfer, or arrived on another day.
 */
public class UndoTransfer {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (by == null || by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can undo a transfer.");
        }
        if (!store.hasPerson(id, pid)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        String from = store.arrivedToday(id, pid);
        if (from == null) {
            throw new InvalidSheetException("Only a transfer made to this sheet today can be undone.");
        }
        Rollup before = Rollup.of(id, store);
        String name = store.personName(id, pid);
        TransferPerson.move(id, pid, from, user, store, audit);
        audit.record(AuditLines.line("PERSON_TRANSFER_UNDONE", id, user, "name=" + name, "to=" + from));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}

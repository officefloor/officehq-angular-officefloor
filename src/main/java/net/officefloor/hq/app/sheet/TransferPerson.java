package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward transfers a person to another sheet by id. Refused, changing nothing, when the user is not a steward,
 * the person is not on the sheet or is retired, the other sheet is this sheet (or archived), or their contact is
 * already in use on the other sheet. A person whose name or alias is in use on the other sheet is merged there into
 * the person using it. This sheet writes PERSON_TRANSFERRED with to=, the other sheet PERSON_TRANSFERRED with from=
 * (then PERSON_MERGED from= into= when merged), each followed by that sheet's rollup lines.
 */
public class TransferPerson {
    public void transfer(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TransferRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (by == null || by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can transfer people.");
        }
        if (request == null || request.to() == null || request.to().isBlank()) {
            throw new InvalidSheetException("Enter the id of the sheet to transfer to.");
        }
        String to = SheetIds.check(request.to());
        if (to.equals(id)) {
            throw new InvalidSheetException("A person cannot be transferred to their own sheet.");
        }
        if (!store.hasPerson(id, pid)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        sheet.set(move(id, pid, to, user, store, audit));
    }

    /**
     * Move the person to the sheet {@code to} by the transfer rules (refused, changing nothing, when that sheet is
     * archived or the store refuses), writing both sheets' transfer and rollup lines; returns this sheet now.
     */
    static SheetResponse move(String id, long pid, String to, String user, SheetStore store, Audit audit)
            throws InvalidSheetException {
        if (store.isRetired(id, pid)) {
            throw new InvalidSheetException("A retired person cannot be transferred.");
        }
        Archives.refuse(to, store);
        store.ensure(to);
        Rollup before = Rollup.of(id, store);
        Rollup beforeTo = Rollup.of(to, store);
        String name = store.personName(id, pid);
        String into = store.transferPerson(id, pid, to);
        audit.record(AuditLines.line("PERSON_TRANSFERRED", id, user, "name=" + name, "to=" + to));
        SheetResponse now = Rollup.record(before, id, user, store, audit);
        audit.record(AuditLines.line("PERSON_TRANSFERRED", to, user, "name=" + name, "from=" + id));
        if (into != null) {
            audit.record(AuditLines.line("PERSON_MERGED", to, user, "from=" + name, "into=" + into));
        }
        Rollup.record(beforeTo, to, user, store, audit);
        return now;
    }
}

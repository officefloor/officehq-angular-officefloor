package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward merges a person into another person on the sheet. Refused, changing nothing, when the user is not a
 * steward, either person is not on the sheet, they are the same person, or either of them is retired.
 */
public class MergePerson {
    public void merge(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody MergeRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (by == null || by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can merge people.");
        }
        if (request == null || request.into() == null) {
            throw new InvalidSheetException("Choose the person to merge into.");
        }
        long into = request.into();
        if (!store.hasPerson(id, pid) || !store.hasPerson(id, into)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        if (pid == into) {
            throw new InvalidSheetException("A person cannot be merged into themselves.");
        }
        if (store.isRetired(id, pid) || store.isRetired(id, into)) {
            throw new InvalidSheetException("A retired person cannot be merged.");
        }
        Rollup before = Rollup.of(id, store);
        String from = store.personName(id, pid);
        String to = store.personName(id, into);
        store.mergePersonUndoable(id, pid, into, by);
        audit.record(AuditLines.line("PERSON_MERGED", id, user, "from=" + from, "into=" + to));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}

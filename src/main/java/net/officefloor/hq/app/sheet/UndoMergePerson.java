package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward undoes the last merge into a person, on the same sheet-today they made it: the merged person is back at
 * the end of the list with the claims that came from them and their own aliases. Refused, changing nothing, on a
 * later day, for anyone else, or when the person has no merge to undo.
 */
public class UndoMergePerson {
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
            throw new InvalidSheetException("Only a steward can undo a merge.");
        }
        if (!store.hasPerson(id, pid)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        SheetStore.KeptMerge merge = store.lastMergeInto(id, pid);
        if (merge == null || merge.undone()) {
            throw new InvalidSheetException("There is no merge into this person to undo.");
        }
        if (!by.equals(merge.mergedBy())) {
            throw new InvalidSheetException("Only the steward who made the merge can undo it.");
        }
        if (!merge.mergedOn().equals(store.today(id))) {
            throw new InvalidSheetException("A merge can only be undone on the day it was made.");
        }
        Rollup before = Rollup.of(id, store);
        String into = store.personName(id, pid);
        store.undoMerge(id, pid, merge);
        String name = store.personName(id, merge.fromId());
        audit.record(AuditLines.line("PERSON_MERGE_UNDONE", id, user, "name=" + name, "from=" + into));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
